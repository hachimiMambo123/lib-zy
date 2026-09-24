package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.TagSaveRequest;
import com.twd.doccenter.module.document.entity.DocTag;
import com.twd.doccenter.module.document.mapper.DocTagMapper;
import com.twd.doccenter.module.document.vo.TagVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 标签管理（需求 M05-015 ~ M05-017）。
 *
 * <p>标签名全局唯一；删除前确认没有文档还在用它——被占用的标签一旦删掉，
 * 文档上"按标签筛选"的口径就断了，宁可让管理员先解绑。
 *
 * <p>线上「新增标签」抽屉里还有「标签编码」一项，结构定义里 {@code doc_tag} 没有对应列，
 * 按"结构以 {@code doc_center.sql} 为准"不实现（口径见 {@code docs/页面清单.md}）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TagService {

    private static final String BIZ_CREATE = "TAG_INSERT";
    private static final String BIZ_UPDATE = "TAG_UPDATE";
    private static final String BIZ_DELETE = "TAG_DELETE";

    private final DocTagMapper tagMapper;
    private final OperLogService operLogService;

    /** 标签列表（带使用量，标签管理页与文档详情的「绑定标签」都用它） */
    public List<TagVo> list() {
        return tagMapper.selectTagsWithCount();
    }

    /** 新增标签 */
    @Transactional
    public Long create(TagSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        String tagName = request.getTagName().trim();
        requireTagNameAvailable(tagName, null);

        DocTag tag = new DocTag();
        tag.setTagName(tagName);
        tag.setColor(trimToNull(request.getColor()));
        tag.setCreatedBy(operator.getUserId());
        tag.setUpdatedBy(operator.getUserId());
        tagMapper.insert(tag);

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, tag.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增标签 tagId={} name={} 操作人={}", tag.getId(), tagName, operator.getUsername());
        return tag.getId();
    }

    /** 编辑标签（名称、颜色） */
    @Transactional
    public void update(Long id, TagSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        requireTag(id);
        String tagName = request.getTagName().trim();
        requireTagNameAvailable(tagName, id);

        DocTag update = new DocTag();
        update.setId(id);
        update.setTagName(tagName);
        update.setColor(trimToNull(request.getColor()));
        update.setUpdatedBy(operator.getUserId());
        if (tagMapper.updateById(update) != 1) {
            fail(BIZ_UPDATE, id, operator, "更新失败，请刷新后重试", httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 删除标签：还有文档在用就拒绝（需求 M05-017） */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        DocTag tag = requireTag(id);
        long documentCount = tagMapper.countDocuments(id);
        if (documentCount > 0) {
            fail(BIZ_DELETE, id, operator,
                    "该标签已被 " + documentCount + " 份文档使用，请先在这些文档上取消绑定", httpRequest);
        }

        tagMapper.deleteById(id);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除标签 tagId={} name={} 操作人={}", id, tag.getTagName(), operator.getUsername());
    }

    private DocTag requireTag(Long id) {
        DocTag tag = id == null ? null : tagMapper.selectById(id);
        if (tag == null) {
            throw new BizException("标签不存在或已被删除，请刷新后重试");
        }
        return tag;
    }

    private void requireTagNameAvailable(String tagName, Long excludeId) {
        DocTag existing = tagMapper.selectOne(Wrappers.<DocTag>lambdaQuery()
                .eq(DocTag::getTagName, tagName));
        if (existing != null && !Objects.equals(existing.getId(), excludeId)) {
            throw new BizException("标签名称已存在：" + tagName);
        }
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message,
                      HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
