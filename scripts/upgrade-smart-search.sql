-- MySQL 8.0；只在本地/部署目标库运行，可重复执行，不重置已启用的配置。
CREATE TABLE IF NOT EXISTS doc_search_chunk (
  id bigint NOT NULL AUTO_INCREMENT,
  document_id bigint NOT NULL,
  version_id bigint NOT NULL,
  chunk_no int NOT NULL,
  chunk_text text NOT NULL,
  content_hash char(64) NOT NULL,
  locator varchar(128) NOT NULL,
  fingerprint char(64) NOT NULL,
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(id), UNIQUE KEY uk_search_chunk_version(version_id,chunk_no),
  KEY idx_search_chunk_document(document_id),
  FULLTEXT KEY ft_search_text(chunk_text) WITH PARSER ngram,
  CONSTRAINT fk_search_chunk_document FOREIGN KEY(document_id) REFERENCES doc_document(id) ON DELETE CASCADE,
  CONSTRAINT fk_search_chunk_version FOREIGN KEY(version_id) REFERENCES doc_version(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 队列保留文档删除后的清理任务，因此不加文档外键。
CREATE TABLE IF NOT EXISTS doc_search_task (
  document_id bigint NOT NULL PRIMARY KEY,
  revision bigint NOT NULL DEFAULT 1,
  status varchar(16) NOT NULL DEFAULT 'PENDING',
  attempts int NOT NULL DEFAULT 0,
  available_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  locked_at datetime NULL,
  claim_token char(36) NULL,
  error_category varchar(40) NULL,
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_search_task_ready(status,available_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO sys_config(config_key,config_name,config_value,value_type,remark,status)
SELECT 'ai.search.enabled','智能检索与文档问答','false',3,'启用前须确认正文、向量化文本和问题发送至配置的云端模型',1
WHERE NOT EXISTS(SELECT 1 FROM sys_config WHERE config_key='ai.search.enabled');

INSERT INTO sys_menu(parent_id,menu_name,menu_type,path,component,permission_code,icon,sort_no,visible,status)
SELECT p.id,'智能检索',2,'/doc/search','doc/search/index','doc:document:smartSearch','Search',5,1,1
FROM sys_menu p WHERE p.path='/doc' AND NOT EXISTS(SELECT 1 FROM sys_menu WHERE path='/doc/search');

INSERT IGNORE INTO sys_role_menu(role_id,menu_id)
SELECT r.id,m.id FROM sys_role r JOIN sys_menu m ON m.path='/doc/search'
WHERE r.role_code IN ('ADMIN','USER','DOC_ADMIN','DEPT_ADMIN','APPROVER');

-- 智能检索下分为文档问答与业务查询（幂等）
UPDATE sys_menu SET menu_type=1, component=NULL WHERE path='/doc/search';
INSERT INTO sys_menu(parent_id,menu_name,menu_type,path,component,permission_code,icon,sort_no,visible,status)
SELECT p.id,'文档问答',2,'/doc/search/qa','doc/search/qa/index','doc:document:smartSearch','Document',1,1,1 FROM sys_menu p WHERE p.path='/doc/search' AND NOT EXISTS(SELECT 1 FROM sys_menu WHERE path='/doc/search/qa');
INSERT INTO sys_menu(parent_id,menu_name,menu_type,path,component,permission_code,icon,sort_no,visible,status)
SELECT p.id,'业务查询',2,'/doc/search/business','doc/search/business/index','doc:document:smartSearch','Search',2,1,1 FROM sys_menu p WHERE p.path='/doc/search' AND NOT EXISTS(SELECT 1 FROM sys_menu WHERE path='/doc/search/business');
INSERT IGNORE INTO sys_role_menu(role_id,menu_id)
SELECT r.id,m.id FROM sys_role r JOIN sys_menu m ON m.path IN ('/doc/search','/doc/search/qa','/doc/search/business') WHERE r.role_code IN ('ADMIN','USER','DOC_ADMIN','DEPT_ADMIN','APPROVER');
