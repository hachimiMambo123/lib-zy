package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.entity.SysUserRole;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.mapper.SysUserRoleMapper;
import com.twd.doccenter.module.system.vo.UserImportResultVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import net.sourceforge.pinyin4j.PinyinHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 用户批量导入（需求 M03-003）：用表格一次性初始化大量人员。
 *
 * <p>约定与行为：
 * <ul>
 *   <li><b>模板列</b>：首行是表头，按名称识别列、顺序不限。必填「真实姓名」（也可写作「姓名」），
 *       可选「登录账号」「手机号」「邮箱」「部门」「岗位/职务」「角色」「备注」——与「新增用户」表单一致；
 *       未填写登录账号时按真实姓名自动生成拼音账号；</li>
 *   <li><b>部门列与角色列填名称</b>：部门填部门名称（唯一才认，重名要报错而不是随便挑一个），
 *       角色填角色名称或编码，多个用逗号、顿号或斜杠分隔；</li>
 *   <li><b>逐行校验、逐行写入</b>：合格行自动导入，有问题的行跳过，并把行号与原因列出来；</li>
 *   <li><b>密码统一用默认密码</b>：管理员导入后通知用户登录，用户自行到个人中心修改。</li>
 * </ul>
 *
 * <p>行号按 Excel 里看到的行号返回（表头是第 1 行，数据从第 2 行开始），方便直接定位修改。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserImportService {

    /** 一次导入的数据行上限：导入是初始化工具，不是日常批量写库通道 */
    static final int MAX_IMPORT_ROWS = 1000;

    private static final int HEADER_ROW_NUM = 1;
    private static final int FIRST_DATA_ROW_NUM = 2;

    private static final String COL_USERNAME = "登录账号";
    private static final String COL_REAL_NAME = "真实姓名";
    private static final String COL_MOBILE = "手机号";
    private static final String COL_EMAIL = "邮箱";
    private static final String COL_DEPT = "部门";
    private static final String COL_JOB_TITLE = "岗位/职务";
    private static final String COL_ROLES = "角色";
    private static final String COL_REMARK = "备注";

    /** 角色索引里按名称存放时的键前缀，避免角色名恰好等于别的角色编码时互相覆盖 */
    private static final String NAME_KEY_PREFIX = "name:";

    private static final Pattern MOBILE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{2,64}$");

    private static final String BIZ_IMPORT = "USER_IMPORT";

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysDeptMapper sysDeptMapper;
    private final PasswordEncoder passwordEncoder;
    private final OperLogService operLogService;

    /**
     * 解析并导入用户表格。
     *
     * <p>文件读取、逐行校验、写库都在一次调用内完成；写库部分在事务里，
     * 中途发生数据库异常时整批回滚，表格数据问题按行跳过。
     */
    @Transactional
    public UserImportResultVo importUsers(MultipartFile file, LoginUser operator, HttpServletRequest httpRequest) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要导入的表格文件");
        }
        // 先在事务外把表格解析成文本行，解析失败（文件损坏、格式不对）不会留下任何半成品数据
        List<Map<String, String>> rows = parse(file);
        UserImportResultVo result = validateAndImport(rows, operator, httpRequest);
        return result;
    }

    /** 解析表格：首行当表头，按名称映射列 */
    private List<Map<String, String>> parse(MultipartFile file) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (InputStream inputStream = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new BizException("表格里没有工作表");
            }
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null) {
                throw new BizException("表格是空的，首行需要是表头");
            }
            Map<String, Integer> columnIndexes = resolveColumns(headerRow);

            for (int rowIndex = headerRow.getRowNum() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isBlankRow(row, columnIndexes)) {
                    continue;
                }
                Map<String, String> values = new LinkedHashMap<>();
                for (Map.Entry<String, Integer> entry : columnIndexes.entrySet()) {
                    values.put(entry.getKey(), cellText(row.getCell(entry.getValue())));
                }
                if (rows.size() >= MAX_IMPORT_ROWS) {
                    throw new BizException("单次导入最多 " + MAX_IMPORT_ROWS + " 行，请拆分后再导入");
                }
                rows.add(values);
            }
        } catch (BizException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            log.warn("用户导入表格解析失败：{}", ex.getMessage());
            throw new BizException("表格解析失败，请确认文件是 .xlsx 或 .xls 格式且未损坏");
        }
        if (rows.isEmpty()) {
            throw new BizException("表格里没有可导入的数据行");
        }
        return rows;
    }

    /** 表头映射：必须包含姓名列，登录账号及其它列按名称可选 */
    private Map<String, Integer> resolveColumns(Row headerRow) {
        Map<String, Integer> indexes = new LinkedHashMap<>();
        for (int cellIndex = headerRow.getFirstCellNum(); cellIndex < headerRow.getLastCellNum(); cellIndex++) {
            String header = cellText(headerRow.getCell(cellIndex));
            if (header.isEmpty()) {
                continue;
            }
            String normalized = header.trim();
            if (indexes.containsKey(normalized)) {
                throw new BizException("表头存在重复列：" + normalized);
            }
            indexes.put(normalized, cellIndex);
        }
        // 常见资料表头都能直接识别；其它列忽略，避免因附加资料列阻断导入。
        Map<String, String> aliases = Map.of("姓名", COL_REAL_NAME, "名字", COL_REAL_NAME,
                "部门名称", COL_DEPT, "岗位", COL_JOB_TITLE, "职务", COL_JOB_TITLE,
                "登录名", COL_USERNAME, "账号", COL_USERNAME, "工号", COL_USERNAME);
        for (String alias : aliases.keySet()) {
            if (indexes.containsKey(alias) && !indexes.containsKey(aliases.get(alias))) {
                indexes.put(aliases.get(alias), indexes.remove(alias));
            }
        }
        if (!indexes.containsKey(COL_REAL_NAME)) {
            throw new BizException("表头至少需要包含「" + COL_REAL_NAME + "」（也可写作「姓名」）列");
        }
        return indexes;
    }

    /**
     * 逐行校验后写入合格行。
     */
    private UserImportResultVo validateAndImport(List<Map<String, String>> rows, LoginUser operator,
                                                 HttpServletRequest httpRequest) {
        SysUser operatorUser = sysUserMapper.selectById(operator.getUserId());
        Long operatorUserId = operatorUser == null ? operator.getUserId() : operatorUser.getId();

        LookupIndex index = buildLookupIndex();
        Map<String, SysDept> deptsByName = index.deptsByName();
        Set<String> ambiguousDeptNames = index.ambiguousDeptNames();
        Map<String, SysRole> rolesByKey = index.rolesByKey();
        Set<String> ambiguousRoleNames = index.ambiguousRoleNames();
        Set<String> existingUsernames = existingUsernames();
        Set<String> existingMobiles = existingContacts(true);
        Set<String> existingEmails = existingContacts(false);

        UserImportResultVo result = new UserImportResultVo();
        result.setTotalRows(rows.size());

        List<ImportRow> pending = new ArrayList<>();
        Set<String> usernamesInFile = new LinkedHashSet<>();
        Set<String> mobilesInFile = new LinkedHashSet<>();
        Set<String> emailsInFile = new LinkedHashSet<>();

        for (int i = 0; i < rows.size(); i++) {
            int rowNum = FIRST_DATA_ROW_NUM + i;
            Map<String, String> row = rows.get(i);
            List<String> rowErrors = new ArrayList<>();

            String realName = row.getOrDefault(COL_REAL_NAME, "").trim();
            if (realName.isEmpty()) {
                rowErrors.add("缺少真实姓名");
            } else if (realName.length() > 64) {
                rowErrors.add("真实姓名长度不能超过 64 个字符");
            }

            String mobile = row.getOrDefault(COL_MOBILE, "").trim();
            if (!mobile.isEmpty() && !MOBILE_PATTERN.matcher(mobile).matches()) {
                rowErrors.add("手机号格式不正确：" + mobile);
            } else if (!mobile.isEmpty() && (existingMobiles.contains(mobile) || mobilesInFile.contains(mobile))) {
                rowErrors.add("手机号已被其他用户使用或在表格内重复：" + mobile);
            }
            String email = row.getOrDefault(COL_EMAIL, "").trim();
            if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
                rowErrors.add("邮箱格式不正确：" + email);
            } else if (!email.isEmpty() && (existingEmails.contains(email.toLowerCase()) || emailsInFile.contains(email.toLowerCase()))) {
                rowErrors.add("邮箱已被其他用户使用或在表格内重复：" + email);
            }

            SysDept dept = null;
            String deptName = row.getOrDefault(COL_DEPT, "").trim();
            if (!deptName.isEmpty()) {
                if (ambiguousDeptNames.contains(deptName)) {
                    rowErrors.add("部门名称重复，无法确定是哪一个：" + deptName);
                } else {
                    dept = deptsByName.get(deptName);
                    if (dept == null) {
                        rowErrors.add("部门不存在：" + deptName);
                    }
                }
            }

            List<Long> roleIds = new ArrayList<>();
            String roleText = row.getOrDefault(COL_ROLES, "").trim();
            if (!roleText.isEmpty()) {
                for (String roleToken : splitTokens(roleText)) {
                    SysRole role = rolesByKey.get(roleToken);
                    if (role == null) {
                        // 编码查不到再按名称找：名称可能重名，重名时报错而不是随便挑一个
                        if (ambiguousRoleNames.contains(roleToken)) {
                            rowErrors.add("角色名称重复，请改用角色编码：" + roleToken);
                            continue;
                        }
                        role = rolesByKey.get(NAME_KEY_PREFIX + roleToken);
                    }
                    if (role == null) {
                        rowErrors.add("角色不存在：" + roleToken);
                    } else if (!Objects.equals(role.getStatus(), EnableStatus.ENABLED)) {
                        rowErrors.add("角色已停用：" + roleToken);
                    } else if (!roleIds.contains(role.getId())) {
                        roleIds.add(role.getId());
                    }
                }
            }

            String username = row.getOrDefault(COL_USERNAME, "").trim();
            if (username.isEmpty() && !realName.isEmpty()) {
                username = pinyinUsername(realName, existingUsernames, usernamesInFile);
            }
            if (!username.isEmpty() && !USERNAME_PATTERN.matcher(username).matches()) {
                rowErrors.add("登录账号只能包含字母、数字、下划线、点和中划线，长度 2-64 个字符");
            } else if (!username.isEmpty() && existingUsernames.contains(username)) {
                rowErrors.add("登录账号已存在：" + username);
            } else if (!username.isEmpty() && !usernamesInFile.add(username)) {
                rowErrors.add("表格内登录账号重复：" + username);
            }

            if (!rowErrors.isEmpty()) {
                for (String error : rowErrors) {
                    result.getErrors().add(new UserImportResultVo.RowError(rowNum, error));
                }
                continue;
            }
            pending.add(new ImportRow(username, realName, mobile, email, dept, row.getOrDefault(COL_JOB_TITLE, "").trim(),
                    roleIds, row.getOrDefault(COL_REMARK, "").trim()));
            if (!mobile.isEmpty()) mobilesInFile.add(mobile);
            if (!email.isEmpty()) emailsInFile.add(email.toLowerCase());
        }

        for (ImportRow row : pending) {
            SysUser user = new SysUser();
            user.setUsername(row.username());
            user.setPassword(passwordEncoder.encode(UserService.DEFAULT_PASSWORD));
            user.setRealName(row.realName());
            user.setMobile(trimToNull(row.mobile()));
            user.setEmail(trimToNull(row.email()));
            user.setDeptId(row.dept() == null ? null : row.dept().getId());
            user.setJobTitle(trimToNull(row.jobTitle()));
            user.setStatus(EnableStatus.ENABLED);
            user.setIsAdmin(0);
            user.setRemark(trimToNull(row.remark()));
            user.setCreatedBy(operatorUserId);
            user.setUpdatedBy(operatorUserId);
            sysUserMapper.insert(user);

            for (Long roleId : row.roleIds()) {
                SysUserRole userRole = new SysUserRole();
                userRole.setUserId(user.getId());
                userRole.setRoleId(roleId);
                sysUserRoleMapper.insert(userRole);
            }
        }

        result.setSuccessCount(pending.size());
        result.setFailureCount(result.getTotalRows() - result.getSuccessCount());
        if (result.getFailureCount() == 0) {
            operLogService.recordSuccess(OperModule.SYSTEM, BIZ_IMPORT, null,
                    operatorUserId, operator.getUsername(), httpRequest);
        } else {
            operLogService.recordFailure(OperModule.SYSTEM, BIZ_IMPORT, null,
                    operatorUserId, operator.getUsername(),
                    "导入完成，成功 " + result.getSuccessCount() + " 条，跳过 " + result.getFailureCount() + " 条", httpRequest);
        }
        log.info("用户导入成功 行数={} 操作人={}", pending.size(), operator.getUsername());
        return result;
    }

    /**
     * 构建部门与角色的匹配索引（一次导入内有效，按调用持有，不放进字段避免并发导入互相覆盖）。
     *
     * <p>部门与角色都只允许通过名称匹配，而名称在库里并不唯一（只有编码唯一），
     * 因此重名时不能"随便挑一个"：这里把重名的名称单独记下来，
     * 等到某一行真的引用它时按行报错并提示改用其他方式区分，。
     */
    private LookupIndex buildLookupIndex() {
        Map<String, SysDept> deptsByName = new HashMap<>();
        Set<String> ambiguousDeptNames = new HashSet<>();
        for (SysDept dept : sysDeptMapper.selectList(null)) {
            String name = dept.getDeptName();
            if (name != null && deptsByName.putIfAbsent(name, dept) != null) {
                ambiguousDeptNames.add(name);
            }
        }

        Map<String, SysRole> rolesByKey = new HashMap<>();
        Set<String> ambiguousRoleNames = new HashSet<>();
        for (SysRole role : sysRoleMapper.selectList(null)) {
            rolesByKey.put(role.getRoleCode(), role);
            if (rolesByKey.putIfAbsent(NAME_KEY_PREFIX + role.getRoleName(), role) != null) {
                ambiguousRoleNames.add(role.getRoleName());
            }
        }
        return new LookupIndex(deptsByName, ambiguousDeptNames, rolesByKey, ambiguousRoleNames);
    }

    /** 库里已有的账号集合：只在导入时查一次，参与"账号重复"校验 */
    private Set<String> existingUsernames() {
        return new LinkedHashSet<>(sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .select(SysUser::getUsername))
                .stream().map(SysUser::getUsername).filter(Objects::nonNull).toList());
    }

    private Set<String> existingContacts(boolean mobile) {
        return new LinkedHashSet<>(sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .select(mobile ? SysUser::getMobile : SysUser::getEmail))
                .stream().map(user -> mobile ? user.getMobile() : user.getEmail())
                .filter(Objects::nonNull).map(value -> mobile ? value : value.toLowerCase()).toList());
    }

    private String pinyinUsername(String realName, Set<String> existing, Set<String> inFile) {
        StringBuilder value = new StringBuilder();
        for (char ch : realName.toCharArray()) {
            String[] py = PinyinHelper.toHanyuPinyinStringArray(ch);
            value.append(py == null ? ch : py[0].replace("1", "").replace("2", "").replace("3", "").replace("4", "").replace("5", "").toLowerCase());
        }
        String base = value.toString().replaceAll("[^A-Za-z0-9_.-]", "");
        if (base.length() < 2) base = "user" + base;
        String candidate = base;
        int suffix = 2;
        while (existing.contains(candidate) || inFile.contains(candidate)) candidate = base + suffix++;
        return candidate;
    }

    private List<String> splitTokens(String text) {
        List<String> tokens = new ArrayList<>();
        for (String token : text.split("[,，、/;；]")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                tokens.add(trimmed);
            }
        }
        return tokens;
    }

    private boolean isBlankRow(Row row, Map<String, Integer> columnIndexes) {
        for (Integer cellIndex : columnIndexes.values()) {
            if (!cellText(row.getCell(cellIndex)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 单元格转文本。
     *
     * <p>数字按"不丢精度、不带科学计数法"输出：账号、手机号这类内容在 Excel 里常被存成数字，
     * 按 double 取会变成 1.388E10 或末尾多一位小数。
     */
    private String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.FORMULA) {
            return cellTextByType(cell, cell.getCachedFormulaResultType());
        }
        return cellTextByType(cell, cell.getCellType());
    }

    private String cellTextByType(Cell cell, CellType type) {
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? cell.getLocalDateTimeCellValue().toLocalDate().toString()
                    : new BigDecimal(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BLANK, ERROR, _NONE -> "";
            default -> "";
        };
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 校验通过后待写入的一行 */
    private record ImportRow(String username, String realName, String mobile, String email, SysDept dept,
                             String jobTitle, List<Long> roleIds, String remark) {
    }

    /** 一次导入内有效的匹配索引：部门按名称、角色按"编码 + 名称"，以及各自的名称重名集合 */
    private record LookupIndex(Map<String, SysDept> deptsByName, Set<String> ambiguousDeptNames,
                               Map<String, SysRole> rolesByKey, Set<String> ambiguousRoleNames) {
    }
}
