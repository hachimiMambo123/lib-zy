package com.twd.doccenter.module.search;

import com.baomidou.mybatisplus.core.*;
import com.twd.doccenter.module.search.mapper.*;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.assertj.core.api.Assertions.*;

/** 专用 33419 端口；必须先核实 datadir，禁止连接既有业务库。 */
@EnabledIfEnvironmentVariable(named="TWD_SEARCH_DB_TEST",matches="true")
class SearchMapperTest {
    static final String ROOT="jdbc:mysql://127.0.0.1:33419/?allowPublicKeyRetrieval=true&useSSL=false&allowMultiQueries=true";
    static final String URL=ROOT.replace("33419/","33419/doc_center_search_test");
    static SqlSessionFactory factory;
    @BeforeAll static void initialize() throws Exception {
        try(var connection=DriverManager.getConnection(ROOT,"root","");var sql=connection.createStatement()) {
            try(var row=sql.executeQuery("SELECT @@datadir")) { row.next();assertThat(row.getString(1)).contains("codex-search-mysql-"); }
            sql.execute("CREATE DATABASE IF NOT EXISTS doc_center_search_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            sql.execute("USE doc_center_search_test");
            String schema=Files.readString(Path.of("../企业图文档管理系统/doc_center.sql"));
            sql.execute("SET FOREIGN_KEY_CHECKS=0");
            for(String table:List.of("doc_search_chunk","doc_search_task","doc_document","doc_version","sys_config","sys_menu","sys_role","sys_role_menu")) sql.execute("DROP TABLE IF EXISTS "+table);
            for(String table:List.of("doc_document","doc_version","sys_config","sys_menu","sys_role","sys_role_menu")) {
                var match=Pattern.compile("CREATE TABLE `"+table+"`[\\s\\S]*?;").matcher(schema);assertThat(match.find()).isTrue();sql.execute(match.group());
            }
            sql.execute("SET FOREIGN_KEY_CHECKS=1");
            sql.execute("INSERT INTO sys_menu(id,parent_id,menu_name,menu_type,path) VALUES(2,0,'文档管理',1,'/doc')");
            sql.execute("INSERT INTO sys_role(id,role_name,role_code) VALUES(1,'管理员','ADMIN'),(2,'用户','USER'),(7,'审计员','AUDITOR')");
            String migration=Files.readString(Path.of("../scripts/upgrade-smart-search.sql"));
            sql.execute(migration);sql.execute(migration);
            try(var row=sql.executeQuery("SELECT COUNT(*) FROM sys_config WHERE config_key='ai.search.enabled' AND config_value='false'")) {row.next();assertThat(row.getInt(1)).isEqualTo(1);}
            try(var row=sql.executeQuery("SELECT COUNT(*) FROM sys_role_menu WHERE role_id=7")) {row.next();assertThat(row.getInt(1)).isZero();}
        }
        var config=new MybatisConfiguration();config.setMapUnderscoreToCamelCase(true);
        config.setEnvironment(new Environment("search-test",new JdbcTransactionFactory(),new UnpooledDataSource("com.mysql.cj.jdbc.Driver",URL,"root","")));
        for(String file:List.of("mapper/search/DocSearchChunkMapper.xml","mapper/search/DocSearchTaskMapper.xml")) {
            try(var stream=SearchMapperTest.class.getClassLoader().getResourceAsStream(file)) {new XMLMapperBuilder(stream,config,file,config.getSqlFragments()).parse();}
        }
        factory=new MybatisSqlSessionFactoryBuilder().build(config);
    }
    @BeforeEach void seed() throws Exception {
        try(var connection=DriverManager.getConnection(URL,"root","");var sql=connection.createStatement()) {
            sql.execute("DELETE FROM doc_search_chunk; DELETE FROM doc_search_task; DELETE FROM doc_version; DELETE FROM doc_document");
            sql.execute("INSERT INTO doc_document(id,doc_no,doc_name,category_id,status,current_version_id) VALUES(1,'TWD-S1','检索文档',1,3,11),(2,'TWD-S2','隔离文档',1,3,12)");
            sql.execute("INSERT INTO doc_version(id,document_id,version_no,version_seq,status,is_current,file_upload_status) VALUES(11,1,'A',1,3,1,2),(12,2,'A',1,3,1,2),(10,1,'OLD',0,3,0,2)");
            sql.execute("INSERT INTO doc_search_chunk(document_id,version_id,chunk_no,chunk_text,content_hash,locator,fingerprint) VALUES(1,11,0,'设备点检安全规范','hash','page:1','fp'),(2,12,0,'机密设备点检','hash','page:2','fp'),(1,10,0,'历史设备点检','hash','page:3','fp')");
        }
    }
    @Test void keywordAlwaysFiltersAllowedAndCurrentVersionsIncludingEmptyScope() {
        try(var session=factory.openSession(true)) {
            var mapper=session.getMapper(DocSearchChunkMapper.class);
            assertThat(mapper.keyword("设备点检",List.of(1L))).hasSize(1).allSatisfy(c -> assertThat(c.getVersionId()).isEqualTo(11L));
            assertThat(mapper.keyword("设备点检",List.of())).isEmpty();
        }
    }
    @Test void claimSkipsLockedAndOldCompletionDoesNotLoseNewEvent() {
        try(var first=factory.openSession(false);var second=factory.openSession(false)) {
            var a=first.getMapper(DocSearchTaskMapper.class);var b=second.getMapper(DocSearchTaskMapper.class);
            a.enqueue(1L);first.commit();
            var task=a.claimable().getFirst();assertThat(b.claimable()).isEmpty();second.commit(true);
            a.claim(1L,"claim-a");first.commit();
            b.enqueue(1L);second.commit(true);
            assertThat(a.complete(1L,task.getRevision(),"wrong-token")).isZero();
            assertThat(a.complete(1L,task.getRevision(),"claim-a")).isEqualTo(1);first.commit();
            var pending=a.claimable();assertThat(pending).hasSize(1);assertThat(pending.getFirst().getRevision()).isEqualTo(2L);
            a.claim(1L,"claim-b");first.commit();
            a.retry(1L,2L,"claim-b","invalid_text",true);first.commit();
            assertThat(a.claimable()).isEmpty();
        }
    }
    @Test void businessRollbackAlsoRollsBackQueueAndArchivedChunksDisappear() throws Exception {
        try(var session=factory.openSession(false)) {session.getMapper(DocSearchTaskMapper.class).enqueue(1L);session.rollback();assertThat(session.getMapper(DocSearchTaskMapper.class).claimable()).isEmpty();}
        try(var connection=DriverManager.getConnection(URL,"root","");var sql=connection.createStatement()) {sql.executeUpdate("UPDATE doc_document SET status=5 WHERE id=1");}
        try(var session=factory.openSession(true)) {assertThat(session.getMapper(DocSearchChunkMapper.class).keyword("设备点检",List.of(1L))).isEmpty();}
    }
    @Test void expiredLeaseCanBeReclaimedAndFailedJobsHaveBoundedRetries() throws Exception {
        try(var session=factory.openSession(true)) {
            var mapper=session.getMapper(DocSearchTaskMapper.class);mapper.enqueue(1L);mapper.claim(1L,"old");
            try(var connection=DriverManager.getConnection(URL,"root","");var sql=connection.createStatement()) {
                sql.executeUpdate("UPDATE doc_search_task SET locked_at=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 11 MINUTE) WHERE document_id=1");
            }
            assertThat(mapper.claimable()).hasSize(1);mapper.claim(1L,"new");
            assertThat(mapper.complete(1L,1L,"old")).isZero();
            mapper.retry(1L,1L,"new","unavailable",false);
            assertThat(mapper.claimable()).isEmpty();
            try(var connection=DriverManager.getConnection(URL,"root","");var sql=connection.createStatement()) {
                sql.executeUpdate("UPDATE doc_search_task SET attempts=4,available_at=CURRENT_TIMESTAMP WHERE document_id=1");
            }
            mapper.claim(1L,"last");mapper.retry(1L,1L,"last","unavailable",false);
            try(var connection=DriverManager.getConnection(URL,"root","");var sql=connection.createStatement();var rows=sql.executeQuery("SELECT status FROM doc_search_task WHERE document_id=1")) {
                rows.next();assertThat(rows.getString(1)).isEqualTo("FAILED");
            }
            mapper.reconcile(1L);
            assertThat(mapper.claimable()).isEmpty();
        }
    }
}
