package com.twd.doccenter.module.workflow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块七（审批流程）的本地环境接口测试：跑真实 HTTP + MySQL + Redis，覆盖
 * 提交审核的状态校验与唯一索引兜底、审批通过/驳回的状态回写、驳回意见必填、
 * 审批任务列表的相关范围与数据范围、审批任务的权限校验、审批配置的各个分支、
 * 文档详情「审批流程」页签、文档作废/归档时进行中审核的自动关闭。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9601 起的固定主键、文档编号统一带 {@code TWD-WFT-} 前缀（刻意避开演示数据 {@code TWD-WF-DEMO-*}：
 * 清理按编号前缀删，撞上前缀会把演示文档一起删掉）；
 * 审批相关用例会临时改 {@code workflow.approval.globalSetting} 配置，跑完恢复原值。
 * 菜单权限用初始化数据里的审批菜单与按钮（{@code scripts/init-local-data.sql}）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class ApprovalApiTest {

    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    private static final String CONFIG_KEY = "workflow.approval.globalSetting";
    private static final String DEFAULT_CONFIG =
            "{\"approvalEnabled\":1,\"approvalMode\":1,\"providerType\":1,"
                    + "\"autoPublishAfterApproved\":0,\"allowRecall\":1,\"allowResubmitAfterReject\":1,\"remark\":\"\"}";

    /** 系统超管：提交审核与审批都用它（线上也是超管自提自审） */
    private static final long ADMIN_ID = 9601L;
    private static final String ADMIN = "twd_wf_admin";
    /** 被授权"可审核"的普通账号：验证非超管也能审批，且任务只出现在相关人的列表里 */
    private static final long APPROVER_ID = 9602L;
    private static final String APPROVER = "twd_wf_approver";
    /** 完全无关的账号：验证审批任务列表与详情都不泄露 */
    private static final long OUTSIDER_ID = 9603L;
    private static final String OUTSIDER = "twd_wf_outsider";

    private static final long APPROVER_ROLE_ID = 9601L;
    private static final long OUTSIDER_ROLE_ID = 9602L;

    /** 初始化数据里的审批菜单与按钮（权限标识来源） */
    private static final long WORKFLOW_MENU_ID = 301L;
    private static final long APPROVE_BUTTON_ID = 3011L;
    private static final long REJECT_BUTTON_ID = 3012L;
    /** 文档台账下的「提交审核」按钮（文档详情版本行上的入口） */
    private static final long SUBMIT_BUTTON_ID = 2054L;

    private static final long CATEGORY_ID = 9601L;
    /** 分类上的两个扩展字段：必填的「材质」与选填的「备注」 */
    private static final long EXT_REQUIRED_FIELD_ID = 9601L;
    private static final long EXT_OPTIONAL_FIELD_ID = 9602L;
    private static final String CATEGORY_CODE = "TWD_WF_CAT";
    private static final long DEPT_ID = 9601L;

    private static final long DOC_A_ID = 9601L;
    private static final String DOC_A_NO = "TWD-WFT-001";
    private static final long DOC_B_ID = 9602L;
    private static final String DOC_B_NO = "TWD-WFT-002";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String approverToken;
    private String outsiderToken;

    /** 原有的审批配置值（跑完恢复；原本没有这一行时删除测试行） */
    private String originalConfig;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '审批测试部门', 'TWD_WF_DEPT', 1, 1)", DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '审批测试审核角色', 'TWD_WF_APPROVER', 4, 1)", APPROVER_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '审批测试无关角色', 'TWD_WF_OUTSIDER', 4, 1)", OUTSIDER_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '审批测试超管', ?, 1, 1)", ADMIN_ID, ADMIN, PASSWORD_HASH, DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '审批测试审核人', ?, 1, 0)", APPROVER_ID, APPROVER, PASSWORD_HASH, DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '审批测试无关人', ?, 1, 0)", OUTSIDER_ID, OUTSIDER, PASSWORD_HASH, DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                APPROVER_ID, APPROVER_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                OUTSIDER_ID, OUTSIDER_ROLE_ID);
        // 评估人：审批任务查看 + 通过 + 驳回；无关账号：只给"审批任务查看"，用来看"任务存在但与我无关"
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                APPROVER_ROLE_ID, WORKFLOW_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                APPROVER_ROLE_ID, APPROVE_BUTTON_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                APPROVER_ROLE_ID, REJECT_BUTTON_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                OUTSIDER_ROLE_ID, WORKFLOW_MENU_ID);

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '审批测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);

        originalConfig = jdbcTemplate.query("SELECT config_value FROM sys_config WHERE config_key = ?",
                rs -> rs.next() ? rs.getString(1) : null, CONFIG_KEY);

        adminToken = login(ADMIN, PASSWORD);
        approverToken = login(APPROVER, PASSWORD);
        outsiderToken = login(OUTSIDER, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
        restoreConfig();
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code = ?", CATEGORY_CODE);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id IN (?, ?)",
                APPROVER_ROLE_ID, OUTSIDER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", APPROVER_ID, OUTSIDER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?, ?)", ADMIN_ID, APPROVER_ID, OUTSIDER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id IN (?, ?)", APPROVER_ROLE_ID, OUTSIDER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = ?", DEPT_ID);
        originalConfig = null;
    }

    /* ------------------------------ 提交审核 ------------------------------ */

    @Test
    @DisplayName("提交审核：版本与文档置待审核，业务单/实例/任务与流转日志成套写入")
    void submitApprovalWritesWholeChain() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        // 配一条"可审核"规则：候选审核人应记到实例上（只作展示）
        grantRule(DOC_A_ID, APPROVER_ID, true);

        long recordId = submit(DOC_A_ID, versionId, "首次送审", adminToken);

        // 文档与版本状态
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(2);
        assertThat(versionStatus(versionId)).isEqualTo(2);
        assertThat(versionApprovalStatus(versionId)).isEqualTo(1);

        // 业务单：业务类型、业务单号取文档编号、业务标题取"文档名称 + 版本号"
        Map<String, Object> record = jdbcTemplate.queryForMap(
                "SELECT business_type, business_no, business_title, status, approval_mode, provider_type, "
                        + "apply_reason, current_instance_id, latest_instance_id, created_name, form_data_text "
                        + "FROM wf_business_record WHERE id = ?", recordId);
        assertThat(record.get("business_type")).isEqualTo("DOC_VERSION_PUBLISH");
        assertThat(record.get("business_no")).isEqualTo(DOC_A_NO);
        assertThat(record.get("business_title")).isEqualTo("审批测试文档 V1");
        assertThat(record.get("status")).isEqualTo(2);
        assertThat(record.get("approval_mode")).isEqualTo(1);
        assertThat(record.get("provider_type")).isEqualTo(1);
        assertThat(record.get("apply_reason")).isEqualTo("首次送审");
        assertThat(record.get("current_instance_id")).isEqualTo(record.get("latest_instance_id"));
        assertThat(record.get("created_name")).isEqualTo("审批测试超管");
        assertThat(String.valueOf(record.get("form_data_text"))).contains("\"versionNo\":\"V1\"");

        // 实例：审核中 + 提交成功，候选审核人里带上被授权的审核人
        Map<String, Object> instance = jdbcTemplate.queryForMap(
                "SELECT status, submit_status, starter_user_id, current_approver_names "
                        + "FROM wf_approval_instance WHERE business_record_id = ?", recordId);
        assertThat(instance.get("status")).isEqualTo(3);
        assertThat(instance.get("submit_status")).isEqualTo(3);
        assertThat(instance.get("starter_user_id")).isEqualTo(ADMIN_ID);
        assertThat(String.valueOf(instance.get("current_approver_names"))).isEqualTo("审批测试审核人");

        // 任务：待处理、未指定处理人、节点为审批、分配时间已写
        Map<String, Object> task = jdbcTemplate.queryForMap(
                "SELECT task_status, node_name, node_type, approver_user_id, assigned_at "
                        + "FROM wf_approval_task WHERE business_record_id = ?", recordId);
        assertThat(task.get("task_status")).isEqualTo(1);
        assertThat(task.get("node_name")).isEqualTo("审批");
        assertThat(task.get("node_type")).isEqualTo("APPROVAL");
        assertThat(task.get("approver_user_id")).isNull();
        assertThat(task.get("assigned_at")).isNotNull();

        // 流转日志：提交一步，前后状态 待提交 → 审核中，均不为空
        List<Map<String, Object>> logs = jdbcTemplate.queryForList(
                "SELECT action_type, before_status, after_status, action_result, comment_text, operator_name "
                        + "FROM wf_approval_log WHERE business_record_id = ? ORDER BY id", recordId);
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).get("action_type")).isEqualTo("SUBMIT");
        assertThat(logs.get(0).get("before_status")).isEqualTo("1");
        assertThat(logs.get(0).get("after_status")).isEqualTo("3");
        assertThat(logs.get(0).get("action_result")).isEqualTo("SUCCESS");
        assertThat(logs.get(0).get("comment_text")).isEqualTo("首次送审");
        assertThat(logs.get(0).get("operator_name")).isEqualTo("审批测试超管");

        // 变更日志：提交审核记 SUBMIT_APPROVAL
        assertThat(changeTypes(DOC_A_ID)).contains("SUBMIT_APPROVAL");
    }

    @Test
    @DisplayName("提交审核的非法流转：重复提交、文件未上传、已发布版本、已作废文档都被拒绝")
    void submitApprovalRejectsIllegalTransitions() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        submit(DOC_A_ID, versionId, null, adminToken);

        // 重复提交：提前查一次给出提示，真正兜底的是唯一索引
        JsonNode duplicated = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicated.path("message").asText()).contains("已有进行中的审核");
        assertThat(countBusinessRecords(versionId)).isEqualTo(1);

        // 已发布版本不能提交：另造一个版本并直接发布
        long publishedVersionId = createDraftVersion(DOC_A_ID, "V2");
        exchange(HttpMethod.PUT, "/api/doc/documents/" + DOC_A_ID + "/versions/" + publishedVersionId + "/publish",
                null, adminToken, HttpStatus.OK);
        JsonNode published = post(submitUrl(DOC_A_ID, publishedVersionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(published.path("message").asText()).contains("只有草稿或已驳回的版本才能提交审核");

        // 文件未上传成功的版本不能提交
        long brokenVersionId = insertBrokenVersion(DOC_A_ID, "V3");
        JsonNode broken = post(submitUrl(DOC_A_ID, brokenVersionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(broken.path("message").asText()).contains("文件尚未上传成功");

        // 已作废的文档不能提交审核
        exchange(HttpMethod.PUT, "/api/doc/documents/" + DOC_A_ID + "/void", Map.of("reason", "测试作废"),
                adminToken, HttpStatus.OK);
        JsonNode voided = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(voided.path("message").asText()).contains("已作废或已归档");
    }

    @Test
    @DisplayName("提交审核的必填扩展字段：必填未填时拒绝提交（选填不拦），补齐后放行")
    void submitApprovalRequiresFilledExtensionFields() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        insertCategoryField(EXT_REQUIRED_FIELD_ID, "TWD_WF_MATERIAL", "材质", 1);
        insertCategoryField(EXT_OPTIONAL_FIELD_ID, "TWD_WF_REMARK", "备注", 0);

        JsonNode blocked = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("扩展字段「材质」为必填项");
        // 被拦下时不留半成品：没有业务单，文档与版本状态都不动
        assertThat(countBusinessRecords(versionId)).isZero();
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(1);
        assertThat(versionStatus(versionId)).isEqualTo(1);

        // 只填选填字段仍然拦：说明拦的是必填项，而不是"一个都不能空"
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, ?)",
                DOC_A_ID, EXT_OPTIONAL_FIELD_ID, "临时备注");
        assertThat(post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST)
                .path("message").asText()).contains("扩展字段「材质」为必填项");

        // 补齐必填字段后放行
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, ?)",
                DOC_A_ID, EXT_REQUIRED_FIELD_ID, "SUS304");
        assertThat(submit(DOC_A_ID, versionId, "补齐后送审", adminToken)).isPositive();
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(2);
    }

    @Test
    @DisplayName("任务列表排序：业务单号与分配时间可排，白名单外的列名按默认顺序且不报错")
    void taskListSupportsColumnSorting() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        createDocument(DOC_B_ID, DOC_B_NO);
        submitAndGetTaskId(DOC_A_ID, createDraftVersion(DOC_A_ID, "V1"), adminToken);
        submitAndGetTaskId(DOC_B_ID, createDraftVersion(DOC_B_ID, "V1"), adminToken);

        // 业务单号：升序 / 降序
        assertThat(taskBusinessNos("&sortField=businessNo&sortOrder=asc"))
                .containsExactly(DOC_A_NO, DOC_B_NO);
        assertThat(taskBusinessNos("&sortField=businessNo&sortOrder=desc"))
                .containsExactly(DOC_B_NO, DOC_A_NO);

        // 分配时间：DOC_B 后提交，倒序时排在前面
        assertThat(taskBusinessNos("&sortField=assignedAt&sortOrder=desc"))
                .containsExactly(DOC_B_NO, DOC_A_NO);

        // 白名单以外的列名、以及不带排序参数：走默认的"分配时间倒序"，两条都在、不报错
        assertThat(taskBusinessNos("&sortField=docName")).hasSize(2);
        assertThat(taskBusinessNos("")).hasSize(2);
    }

    /** 按查询串取任务列表里的业务单号（只要本用例造的两条，顺序即服务端返回顺序） */
    private List<String> taskBusinessNos(String extraQuery) {
        JsonNode records = get("/api/workflow/tasks?pageNum=1&pageSize=20" + extraQuery, adminToken, HttpStatus.OK)
                .path("data").path("records");
        List<String> result = new java.util.ArrayList<>();
        records.forEach(row -> {
            String businessNo = row.path("businessNo").asText();
            // 初始化数据里还有演示单据（TWD-WF-DEMO-*），只保留本用例造的两条
            if (businessNo.startsWith("TWD-WFT-")) {
                result.add(businessNo);
            }
        });
        return result;
    }

    @Test
    @DisplayName("提交审核的权限：没有提交审核权限标识的账号被服务端拦下")
    void submitApprovalRequiresPermission() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        JsonNode forbidden = post(submitUrl(DOC_A_ID, versionId), null, outsiderToken, HttpStatus.FORBIDDEN);
        assertThat(forbidden.path("message").asText()).contains("没有该操作的权限");
        assertThat(countBusinessRecords(versionId)).isZero();
    }

    /* ------------------------------ 审批处理 ------------------------------ */

    @Test
    @DisplayName("审批通过（不自动发布）：版本盖审批通过章回到草稿，任务/实例/单据全部收口")
    void approveWithoutAutoPublish() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        post("/api/workflow/tasks/" + taskId + "/approve", Map.of("comment", "资料齐全，同意"), adminToken,
                HttpStatus.OK);

        assertThat(taskStatus(taskId)).isEqualTo(2);
        Map<String, Object> task = jdbcTemplate.queryForMap(
                "SELECT action_result, comment_text, approver_user_id, approver_name, finished_at "
                        + "FROM wf_approval_task WHERE id = ?", taskId);
        assertThat(task.get("action_result")).isEqualTo("PASS");
        assertThat(task.get("comment_text")).isEqualTo("资料齐全，同意");
        assertThat(task.get("approver_user_id")).isEqualTo(ADMIN_ID);
        assertThat(task.get("approver_name")).isEqualTo("审批测试超管");
        assertThat(task.get("finished_at")).isNotNull();

        // 单据与实例：已通过，current_instance_id 清空但保留最近一次实例
        Map<String, Object> record = jdbcTemplate.queryForMap(
                "SELECT status, current_instance_id, latest_instance_id, approved_at, result_summary "
                        + "FROM wf_business_record WHERE business_id = ?", versionId);
        assertThat(record.get("status")).isEqualTo(3);
        assertThat(record.get("current_instance_id")).isNull();
        assertThat(record.get("latest_instance_id")).isNotNull();
        assertThat(record.get("approved_at")).isNotNull();
        assertThat(String.valueOf(record.get("result_summary"))).contains("审批通过");
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM wf_approval_instance "
                + "WHERE business_record_id = (SELECT business_record_id FROM wf_approval_task WHERE id = ?)",
                Integer.class, taskId)).isEqualTo(4);

        // 版本回到草稿但审批状态是"审批通过"，文档回到草稿（还没有生效版本）
        assertThat(versionStatus(versionId)).isEqualTo(1);
        assertThat(versionApprovalStatus(versionId)).isEqualTo(2);
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(1);

        // 流转日志两行：提交 + 通过，前后状态都不留空
        List<Map<String, Object>> logs = jdbcTemplate.queryForList(
                "SELECT action_type, before_status, after_status FROM wf_approval_log "
                        + "WHERE business_record_id = (SELECT business_record_id FROM wf_approval_task WHERE id = ?) "
                        + "ORDER BY id", taskId);
        assertThat(logs).hasSize(2);
        assertThat(logs.get(1).get("action_type")).isEqualTo("APPROVE");
        assertThat(logs.get(1).get("before_status")).isEqualTo("3");
        assertThat(logs.get(1).get("after_status")).isEqualTo("4");

        assertThat(changeTypes(DOC_A_ID)).contains("SUBMIT_APPROVAL", "APPROVE");

        // 通过后可以发布，发布后成为当前版本
        exchange(HttpMethod.PUT, "/api/doc/documents/" + DOC_A_ID + "/versions/" + versionId + "/publish",
                null, adminToken, HttpStatus.OK);
        assertThat(versionStatus(versionId)).isEqualTo(3);
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(3);
    }

    @Test
    @DisplayName("审批驳回：必须填意见，驳回后版本置已驳回，申请人可修改后重新提交")
    void rejectRequiresOpinionAndAllowsResubmit() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        // 空意见被拒，且什么都不写
        JsonNode empty = post("/api/workflow/tasks/" + taskId + "/reject", Map.of("comment", "  "), adminToken,
                HttpStatus.BAD_REQUEST);
        assertThat(empty.path("message").asText()).contains("驳回必须填写审批意见");
        assertThat(taskStatus(taskId)).isEqualTo(1);
        assertThat(versionStatus(versionId)).isEqualTo(2);

        post("/api/workflow/tasks/" + taskId + "/reject", Map.of("comment", "图号与图纸不一致，请修改"),
                adminToken, HttpStatus.OK);
        assertThat(taskStatus(taskId)).isEqualTo(3);
        assertThat(versionStatus(versionId)).isEqualTo(4);
        assertThat(versionApprovalStatus(versionId)).isEqualTo(3);
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM wf_business_record WHERE business_id = ?",
                Integer.class, versionId)).isEqualTo(4);

        // 重新提交：被驳回后重新提交是"新单据 + 新实例"（同一版本的完整流转在审批流程页签里跨单据汇总）
        long secondTaskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);
        assertThat(secondTaskId).isNotEqualTo(taskId);
        assertThat(countBusinessRecords(versionId)).isEqualTo(2);
        Map<String, Object> record = jdbcTemplate.queryForMap(
                "SELECT status, latest_instance_id FROM wf_business_record WHERE business_id = ? "
                        + "ORDER BY id DESC LIMIT 1", versionId);
        assertThat(record.get("status")).isEqualTo(2);
        assertThat(record.get("latest_instance_id")).isNotNull();
        assertThat(versionStatus(versionId)).isEqualTo(2);

        post("/api/workflow/tasks/" + secondTaskId + "/approve", null, adminToken, HttpStatus.OK);
        assertThat(versionStatus(versionId)).isEqualTo(1);
        assertThat(versionApprovalStatus(versionId)).isEqualTo(2);
    }

    @Test
    @DisplayName("审批处理的非法流转：已处理的任务不能再处理，没有审核权限的账号被拦下")
    void handleTaskRejectsIllegalCases() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        // 无关账号：有"审批任务查看"标识，但这条任务与他无关 → 按不存在处理；处理更没有权限
        get("/api/workflow/tasks/" + taskId, outsiderToken, HttpStatus.NOT_FOUND);
        post("/api/workflow/tasks/" + taskId + "/approve", null, outsiderToken, HttpStatus.FORBIDDEN);

        post("/api/workflow/tasks/" + taskId + "/approve", null, adminToken, HttpStatus.OK);
        JsonNode again = post("/api/workflow/tasks/" + taskId + "/approve", null, adminToken,
                HttpStatus.BAD_REQUEST);
        assertThat(again.path("message").asText()).contains("该任务已处理");
        JsonNode rejectAgain = post("/api/workflow/tasks/" + taskId + "/reject", Map.of("comment", "再驳一次"),
                adminToken, HttpStatus.BAD_REQUEST);
        assertThat(rejectAgain.path("message").asText()).contains("该任务已处理");
    }

    @Test
    @DisplayName("非超管审核人：被文档权限规则授权后能在任务列表看到待办并通过审批")
    void approverSeesTodoAndCanApprove() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        grantRule(DOC_A_ID, APPROVER_ID, true);
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        // 审核人：任务列表里能看到这条待办
        JsonNode page = get("/api/workflow/tasks?pageNum=1&pageSize=20&taskStatus=1&keyword=TWD-WFT-",
                approverToken, HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(1);
        JsonNode row = page.path("records").get(0);
        assertThat(row.path("id").asLong()).isEqualTo(taskId);
        assertThat(row.path("businessNo").asText()).isEqualTo(DOC_A_NO);
        assertThat(row.path("businessTitle").asText()).isEqualTo("审批测试文档 V1");
        assertThat(row.path("docName").asText()).isEqualTo("审批测试文档");
        assertThat(row.path("versionNo").asText()).isEqualTo("V1");
        assertThat(row.path("providerType").asInt()).isEqualTo(1);
        assertThat(row.path("starterName").asText()).isEqualTo("审批测试超管");
        assertThat(row.path("taskStatus").asInt()).isEqualTo(1);

        // 详情里 canApprove 为真，且带上文档版本信息与附件
        JsonNode detail = get("/api/workflow/tasks/" + taskId, approverToken, HttpStatus.OK).path("data");
        assertThat(detail.path("canApprove").asBoolean()).isTrue();
        assertThat(detail.path("docNo").asText()).isEqualTo(DOC_A_NO);
        assertThat(detail.path("categoryName").asText()).isEqualTo("审批测试分类");
        assertThat(detail.path("ownerName").asText()).isEqualTo("审批测试超管");
        assertThat(detail.path("fileName").asText()).isEqualTo("审批测试版本.pdf");
        assertThat(detail.path("fileExt").asText()).isEqualTo("pdf");

        post("/api/workflow/tasks/" + taskId + "/approve", Map.of("comment", "审核人通过"), approverToken,
                HttpStatus.OK);
        assertThat(taskStatus(taskId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT approver_user_id FROM wf_approval_task WHERE id = ?",
                Long.class, taskId)).isEqualTo(APPROVER_ID);

        // 处理完之后仍能在自己的列表里回看（按"我处理过的"命中）
        JsonNode handled = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-", approverToken,
                HttpStatus.OK).path("data");
        assertThat(handled.path("total").asLong()).isEqualTo(1);
        assertThat(handled.path("records").get(0).path("taskStatus").asInt()).isEqualTo(2);
    }

    /* ------------------------------ 审批流程页签 ------------------------------ */

    @Test
    @DisplayName("审批流程页签：草稿无流转记录，提交后给出当前节点与节点表")
    void approvalFlowTabShowsNodes() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");

        JsonNode draftFlow = flow(DOC_A_ID, null);
        assertThat(draftFlow.path("documentStatus").asInt()).isEqualTo(1);
        assertThat(draftFlow.path("versionId").asLong()).isEqualTo(versionId);
        assertThat(draftFlow.path("versions")).hasSize(1);
        assertThat(draftFlow.path("flowName").isNull()).isTrue();
        assertThat(draftFlow.path("currentNode").isNull()).isTrue();
        assertThat(draftFlow.path("nodes")).isEmpty();

        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        JsonNode pendingFlow = flow(DOC_A_ID, null);
        assertThat(pendingFlow.path("documentStatus").asInt()).isEqualTo(2);
        assertThat(pendingFlow.path("currentNode").asText()).isEqualTo("审批");
        assertThat(pendingFlow.path("nodes")).hasSize(1);
        assertThat(pendingFlow.path("nodes").get(0).path("actionType").asText()).isEqualTo("SUBMIT");

        post("/api/workflow/tasks/" + taskId + "/approve", Map.of("comment", "同意发布"), adminToken,
                HttpStatus.OK);

        JsonNode doneFlow = flow(DOC_A_ID, null);
        assertThat(doneFlow.path("nodes")).hasSize(2);
        assertThat(doneFlow.path("nodes").get(0).path("actionType").asText()).isEqualTo("APPROVE");
        assertThat(doneFlow.path("nodes").get(0).path("afterStatus").asText()).isEqualTo("4");
        assertThat(doneFlow.path("nodes").get(0).path("operatorName").asText()).isEqualTo("审批测试超管");
        assertThat(doneFlow.path("nodes").get(0).path("commentText").asText()).isEqualTo("同意发布");
        assertThat(doneFlow.path("nodes").get(1).path("actionType").asText()).isEqualTo("SUBMIT");
        assertThat(doneFlow.path("currentNode").isNull()).isTrue();
    }

    @Test
    @DisplayName("版本筛选：可指定版本查看该版本的流转记录，未指定时取当前版本")
    void approvalFlowVersions() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long firstVersionId = createDraftVersion(DOC_A_ID, "V1");
        long secondVersionId = createDraftVersion(DOC_A_ID, "V2");
        submit(DOC_A_ID, firstVersionId, null, adminToken);

        // 两个版本都没有当前版本（都还没发布）：默认取最新一个（版本序号大的 V2）
        JsonNode defaultFlow = flow(DOC_A_ID, null);
        assertThat(defaultFlow.path("versionId").asLong()).isEqualTo(secondVersionId);
        assertThat(defaultFlow.path("nodes")).isEmpty();

        JsonNode firstFlow = flow(DOC_A_ID, firstVersionId);
        assertThat(firstFlow.path("versionId").asLong()).isEqualTo(firstVersionId);
        assertThat(firstFlow.path("nodes")).hasSize(1);
        assertThat(firstFlow.path("versions")).hasSize(2);
    }

    /* ------------------------------ 审批配置分支 ------------------------------ */

    @Test
    @DisplayName("审批配置：关闭审批、外部审批平台、免审直发、禁止重提四种情况都明确拒绝提交")
    void approvalConfigBranches() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");

        updateConfigValue("{\"approvalEnabled\":0,\"approvalMode\":1,\"providerType\":1}");
        JsonNode disabled = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(disabled.path("message").asText()).contains("审批功能已关闭");

        updateConfigValue("{\"approvalEnabled\":1,\"approvalMode\":2,\"providerType\":2}");
        JsonNode external = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(external.path("message").asText()).contains("外部审批平台");

        updateConfigValue("{\"approvalEnabled\":1,\"approvalMode\":3,\"providerType\":1}");
        JsonNode autoPublish = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(autoPublish.path("message").asText()).contains("免审直发");

        // 配置不允许驳回后重提：先按允许的配置走一轮驳回，再改配置重提
        updateConfigValue(DEFAULT_CONFIG);
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);
        post("/api/workflow/tasks/" + taskId + "/reject", Map.of("comment", "退回修改"), adminToken,
                HttpStatus.OK);
        updateConfigValue("{\"approvalEnabled\":1,\"approvalMode\":1,\"providerType\":1,"
                + "\"allowResubmitAfterReject\":0}");
        JsonNode resubmit = post(submitUrl(DOC_A_ID, versionId), null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(resubmit.path("message").asText()).contains("不允许驳回后重新提交");
    }

    @Test
    @DisplayName("审批通过后自动发布：配置为 1 时版本直接成为当前版本，文档已发布")
    void autoPublishAfterApproved() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        updateConfigValue("{\"approvalEnabled\":1,\"approvalMode\":1,\"providerType\":1,"
                + "\"autoPublishAfterApproved\":1,\"allowResubmitAfterReject\":1}");
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        post("/api/workflow/tasks/" + taskId + "/approve", Map.of("comment", "同意"), adminToken, HttpStatus.OK);

        assertThat(versionStatus(versionId)).isEqualTo(3);
        assertThat(documentStatus(DOC_A_ID)).isEqualTo(3);
        Map<String, Object> document = jdbcTemplate.queryForMap(
                "SELECT current_version_id, latest_version_no FROM doc_document WHERE id = ?", DOC_A_ID);
        assertThat(document.get("current_version_id")).isEqualTo(versionId);
        assertThat(document.get("latest_version_no")).isEqualTo("V1");
        assertThat(jdbcTemplate.queryForObject("SELECT is_current FROM doc_version WHERE id = ?",
                Integer.class, versionId)).isEqualTo(1);
        assertThat(changeTypes(DOC_A_ID)).contains("APPROVE", "PUBLISH");
    }

    @Test
    @DisplayName("审核中的版本不能直接发布：状态流转由审批把着")
    void pendingVersionCannotBePublishedDirectly() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        submitAndGetTaskId(DOC_A_ID, versionId, adminToken);
        JsonNode response = exchange(HttpMethod.PUT, "/api/doc/documents/" + DOC_A_ID + "/versions/"
                + versionId + "/publish", null, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(response.path("message").asText()).contains("正在审核中");
    }

    @Test
    @DisplayName("文档作废：进行中的审核被关闭，版本退回草稿，任务不再可处理")
    void voidDocumentClosesActiveApproval() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        long versionId = createDraftVersion(DOC_A_ID, "V1");
        long taskId = submitAndGetTaskId(DOC_A_ID, versionId, adminToken);

        exchange(HttpMethod.PUT, "/api/doc/documents/" + DOC_A_ID + "/void", Map.of("reason", "资料作废"),
                adminToken, HttpStatus.OK);

        assertThat(documentStatus(DOC_A_ID)).isEqualTo(4);
        assertThat(versionStatus(versionId)).isEqualTo(1);
        assertThat(versionApprovalStatus(versionId)).isEqualTo(0);
        assertThat(taskStatus(taskId)).isEqualTo(6);
        Map<String, Object> record = jdbcTemplate.queryForMap(
                "SELECT status, current_instance_id, closed_at, result_summary FROM wf_business_record "
                        + "WHERE business_id = ?", versionId);
        assertThat(record.get("status")).isEqualTo(6);
        assertThat(record.get("current_instance_id")).isNull();
        assertThat(record.get("closed_at")).isNotNull();
        assertThat(String.valueOf(record.get("result_summary"))).contains("文档已作废");

        // 关闭动作也留痕：流转日志多一条 CLOSE，前后状态 审核中 → 已关闭
        List<Map<String, Object>> logs = jdbcTemplate.queryForList(
                "SELECT action_type, before_status, after_status FROM wf_approval_log "
                        + "WHERE business_record_id = (SELECT business_record_id FROM wf_approval_task WHERE id = ?) "
                        + "ORDER BY id", taskId);
        assertThat(logs).hasSize(2);
        assertThat(logs.get(1).get("action_type")).isEqualTo("CLOSE");
        assertThat(logs.get(1).get("before_status")).isEqualTo("3");
        assertThat(logs.get(1).get("after_status")).isEqualTo("7");
        assertThat(changeTypes(DOC_A_ID)).contains("UPDATE_META");

        // 关闭后的任务不能再处理（任务是"已取消"，提示说清是已处理过的）
        JsonNode handled = post("/api/workflow/tasks/" + taskId + "/approve", null, adminToken,
                HttpStatus.BAD_REQUEST);
        assertThat(handled.path("message").asText()).contains("该任务已处理（已取消）");
    }

    /* ------------------------------ 任务列表筛选 ------------------------------ */

    @Test
    @DisplayName("任务列表：按业务类型与关键词筛选，超管看全部、申请人看自己提交的单子")
    void taskListFilters() throws Exception {
        createDocument(DOC_A_ID, DOC_A_NO);
        createDocument(DOC_B_ID, DOC_B_NO);
        // 审核人需要能提交自己那份文档：给"提交审核"标识与文档级"查看 + 上传版本"规则（不给审核）
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                APPROVER_ROLE_ID, SUBMIT_BUTTON_ID);
        grantRule(DOC_B_ID, APPROVER_ID, false);
        // 权限在登录时加载进会话，补授之后重新登录一次才生效
        approverToken = login(APPROVER, PASSWORD);
        long firstTaskId = submitAndGetTaskId(DOC_A_ID, createDraftVersion(DOC_A_ID, "V1"), adminToken);
        long secondTaskId = submitAndGetTaskId(DOC_B_ID, createDraftVersion(DOC_B_ID, "V1"), approverToken);

        JsonNode all = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-", adminToken,
                HttpStatus.OK).path("data");
        assertThat(all.path("total").asLong()).isEqualTo(2);

        JsonNode byStatus = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-&taskStatus=2",
                adminToken, HttpStatus.OK).path("data");
        assertThat(byStatus.path("total").asLong()).isZero();

        JsonNode byType = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-"
                + "&businessType=DOC_VERSION_PUBLISH", adminToken, HttpStatus.OK).path("data");
        assertThat(byType.path("total").asLong()).isEqualTo(2);
        JsonNode otherType = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-&businessType=OTHER",
                adminToken, HttpStatus.OK).path("data");
        assertThat(otherType.path("total").asLong()).isZero();

        // 关键词按文档名称也能命中
        JsonNode byDocName = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=审批测试文档", adminToken,
                HttpStatus.OK).path("data");
        assertThat(byDocName.path("total").asLong()).isEqualTo(2);

        // 审核人没有拿到权限规则时：两条都不是他的待办；但第二条是他自己提交的，看得见
        JsonNode approverPage = get("/api/workflow/tasks?pageNum=1&pageSize=20&keyword=TWD-WFT-", approverToken,
                HttpStatus.OK).path("data");
        assertThat(approverPage.path("total").asLong()).isEqualTo(1);
        assertThat(approverPage.path("records").get(0).path("id").asLong()).isEqualTo(secondTaskId);
        assertThat(approverPage.path("records").get(0).path("starterName").asText()).isEqualTo("审批测试审核人");
        assertThat(firstTaskId).isNotEqualTo(secondTaskId);
    }

    /* ------------------------------ 测试工具 ------------------------------ */

    /** 在测试分类上挂一个扩展字段定义（`required` 传 1 表示必填） */
    private void insertCategoryField(long id, String fieldCode, String fieldName, int required) {
        jdbcTemplate.update("INSERT INTO doc_category_field (id, category_id, field_code, field_name, field_type, "
                        + "is_required, is_searchable, sort_no, status) VALUES (?, ?, ?, ?, 1, ?, 0, 1, 1)",
                id, CATEGORY_ID, fieldCode, fieldName, required);
    }

    private void createDocument(long id, String docNo) {        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, dept_id, owner_user_id, "
                        + "access_policy, confidentiality_level, control_level, status, source_type, created_by) "
                        + "VALUES (?, ?, '审批测试文档', ?, ?, ?, 2, 1, 1, 1, 1, ?)",
                id, docNo, CATEGORY_ID, DEPT_ID, ADMIN_ID, ADMIN_ID);
    }

    /** 建一个文件已上传成功的草稿版本 */
    private long createDraftVersion(long documentId, String versionNo) {
        long fileId = insertFileObject();
        Integer maxSeq = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(version_seq), 0) + 1 FROM doc_version WHERE document_id = ?",
                Integer.class, documentId);
        jdbcTemplate.update("INSERT INTO doc_version (document_id, version_no, version_seq, version_type, status, "
                        + "file_id, file_upload_status, file_uploaded_at, is_current, approval_status, "
                        + "change_summary, created_by) "
                        + "VALUES (?, ?, ?, 1, 1, ?, 2, NOW(), 0, 0, '审批测试版本', ?)",
                documentId, versionNo, maxSeq == null ? 1 : maxSeq, fileId, ADMIN_ID);
        return latestVersionId(documentId);
    }

    /** 建一个"文件上传失败"的草稿版本，用于验证提交审核前的文件校验 */
    private long insertBrokenVersion(long documentId, String versionNo) {
        long id = 9699L;
        jdbcTemplate.update("INSERT INTO doc_version (id, document_id, version_no, version_seq, version_type, "
                        + "status, file_upload_status, is_current, approval_status, created_by) "
                        + "VALUES (?, ?, ?, 900, 1, 1, 3, 0, 0, ?)",
                id, documentId, versionNo, ADMIN_ID);
        return id;
    }

    private long latestVersionId(long documentId) {
        Long id = jdbcTemplate.queryForObject("SELECT id FROM doc_version WHERE document_id = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, documentId);
        return id == null ? 0L : id;
    }

    private long insertFileObject() {
        jdbcTemplate.update("INSERT INTO doc_file_object (bucket_name, object_key, original_file_name, "
                        + "stored_file_name, file_ext, content_type, file_size, upload_status, storage_type, created_by) "
                        + "VALUES ('doc-center', ?, '审批测试版本.pdf', 'wf-test.pdf', 'pdf', 'application/pdf', "
                        + "256, 1, 1, ?)", "doc/202609/twd-wf-" + System.nanoTime() + ".pdf", ADMIN_ID);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM doc_file_object WHERE created_by = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, ADMIN_ID);
        return id == null ? 0L : id;
    }

    /** 给文档配一条权限规则：查看 + 上传版本（可提交审核），审核开关按参数给 */
    private void grantRule(long documentId, long userId, boolean canApprove) {
        jdbcTemplate.update("INSERT INTO doc_permission_rule (target_type, target_id, subject_type, subject_id, "
                        + "can_view, can_download, can_upload_version, can_edit_meta, can_publish, can_approve, "
                        + "can_void, created_by) VALUES (2, ?, 3, ?, 1, 1, 1, 0, 0, ?, 0, ?)",
                documentId, userId, canApprove ? 1 : 0, ADMIN_ID);
    }

    private String submitUrl(long documentId, long versionId) {
        return "/api/doc/documents/" + documentId + "/versions/" + versionId + "/submit-approval";
    }

    private long submit(long documentId, long versionId, String applyReason, String token) {
        JsonNode response = post(submitUrl(documentId, versionId),
                applyReason == null ? null : Map.of("applyReason", applyReason), token, HttpStatus.OK);
        return response.path("data").asLong();
    }

    private long submitAndGetTaskId(long documentId, long versionId, String token) {
        long recordId = submit(documentId, versionId, null, token);
        Long taskId = jdbcTemplate.queryForObject("SELECT id FROM wf_approval_task WHERE business_record_id = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, recordId);
        assertThat(taskId).isNotNull();
        return taskId;
    }

    private JsonNode flow(long documentId, Long versionId) {
        String url = "/api/doc/documents/" + documentId + "/approval-flow"
                + (versionId == null ? "" : "?versionId=" + versionId);
        return get(url, adminToken, HttpStatus.OK).path("data");
    }

    private int documentStatus(long documentId) {
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM doc_document WHERE id = ?",
                Integer.class, documentId);
        return status == null ? -1 : status;
    }

    private int versionStatus(long versionId) {
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM doc_version WHERE id = ?",
                Integer.class, versionId);
        return status == null ? -1 : status;
    }

    private int versionApprovalStatus(long versionId) {
        Integer status = jdbcTemplate.queryForObject("SELECT approval_status FROM doc_version WHERE id = ?",
                Integer.class, versionId);
        return status == null ? -1 : status;
    }

    private int taskStatus(long taskId) {
        Integer status = jdbcTemplate.queryForObject("SELECT task_status FROM wf_approval_task WHERE id = ?",
                Integer.class, taskId);
        return status == null ? -1 : status;
    }

    private int countBusinessRecords(long versionId) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM wf_business_record WHERE business_id = ?",
                Integer.class, versionId);
        return count == null ? -1 : count;
    }

    private List<String> changeTypes(long documentId) {
        return jdbcTemplate.queryForList("SELECT change_type FROM doc_change_log WHERE document_id = ? "
                + "ORDER BY id", String.class, documentId);
    }

    /** 改审批配置：没有这一行时插一条（跑完由 restoreConfig 恢复或删除） */
    private void updateConfigValue(String json) {
        int rows = jdbcTemplate.update("UPDATE sys_config SET config_value = ?, value_type = 4, status = 1 "
                + "WHERE config_key = ?", json, CONFIG_KEY);
        if (rows == 0) {
            jdbcTemplate.update("INSERT INTO sys_config (config_key, config_name, config_value, value_type, status) "
                    + "VALUES (?, '审批全局配置', ?, 4, 1)", CONFIG_KEY, json);
        }
    }

    private void restoreConfig() {
        if (originalConfig != null) {
            jdbcTemplate.update("UPDATE sys_config SET config_value = ? WHERE config_key = ?",
                    originalConfig, CONFIG_KEY);
        } else {
            jdbcTemplate.update("DELETE FROM sys_config WHERE config_key = ?", CONFIG_KEY);
        }
    }

    private void cleanUp() {
        // 测试文档名下版本的ID子查询（cleanUp 里多处复用，id 要限定表别名，否则与 doc_document.id 歧义）
        String testVersionIds = "(SELECT v.id FROM doc_version v JOIN doc_document d ON d.id = v.document_id "
                + "WHERE d.doc_no LIKE 'TWD-WFT-%')";
        jdbcTemplate.update("DELETE l FROM wf_approval_log l JOIN wf_business_record br "
                + "ON br.id = l.business_record_id WHERE br.business_id IN " + testVersionIds);
        jdbcTemplate.update("DELETE t FROM wf_approval_task t JOIN wf_business_record br "
                + "ON br.id = t.business_record_id WHERE br.business_id IN " + testVersionIds);
        jdbcTemplate.update("DELETE i FROM wf_approval_instance i JOIN wf_business_record br "
                + "ON br.id = i.business_record_id WHERE br.business_id IN " + testVersionIds);
        jdbcTemplate.update("DELETE FROM wf_business_record WHERE business_id IN " + testVersionIds);
        jdbcTemplate.update("DELETE FROM doc_change_log WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-WFT-%')");
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 2 AND target_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-WFT-%')");
        jdbcTemplate.update("DELETE FROM doc_document_ext WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-WFT-%')");
        jdbcTemplate.update("DELETE FROM doc_category_field WHERE category_id = ?", CATEGORY_ID);
        jdbcTemplate.update("DELETE FROM doc_version WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-WFT-%')");
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-WFT-%'");
        jdbcTemplate.update("DELETE FROM doc_file_object WHERE original_file_name = '审批测试版本.pdf'");
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login",
                Map.of("username", username, "password", password), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return readTree(response.getBody()).path("data").path("token").asText();
    }

    private JsonNode get(String url, String token, HttpStatus expected) {
        return exchange(HttpMethod.GET, url, null, token, expected);
    }

    private JsonNode post(String url, Object body, String token, HttpStatus expected) {
        return exchange(HttpMethod.POST, url, body, token, expected);
    }

    private JsonNode exchange(HttpMethod method, String url, Object body, String token, HttpStatus expected) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        String payload = body == null ? null : writeJson(body);
        ResponseEntity<String> response = restTemplate.exchange(url, method, new HttpEntity<>(payload, headers),
                String.class);
        assertThat(response.getStatusCode())
                .as("url=%s body=%s response=%s", url, payload, response.getBody())
                .isEqualTo(expected);
        return readTree(response.getBody());
    }

    private String writeJson(Object body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception ex) {
            throw new IllegalStateException("请求体序列化失败", ex);
        }
    }

    private JsonNode readTree(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new IllegalStateException("响应体不是合法 JSON：" + body, ex);
        }
    }
}
