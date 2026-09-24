package com.twd.doccenter.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录会话存储（Redis）。
 *
 * <p>JWT 本身无状态，会话状态放 Redis 才能做到「账号停用、重置密码、角色权限调整后旧会话立即失效」。
 * 校验流程：解析令牌拿到 jti → 用 jti 查会话 → 查不到即视为已失效。
 *
 * <p>除按令牌索引外，还维护「用户 → 令牌」索引（一个 Redis Set）：
 * 停用账号、重置密码、本人修改密码时按用户维度批量删除会话，不必遍历全部键。
 * 会话自然过期后索引成员会变成脏数据，批量失效时逐个删除即可（删不存在的键不报错），
 * 索引本身也带过期时间，不会长期堆积。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginSessionStore {

    private static final String SESSION_KEY_PREFIX = "doc-center:session:";
    private static final String USER_SESSION_KEY_PREFIX = "doc-center:user-sessions:";

    private final RedisTemplate<String, Object> redisTemplate;

    /** 写入会话，有效期与令牌一致，同时登记到用户维度的索引 */
    public void save(String tokenId, LoginUser loginUser, Duration ttl) {
        redisTemplate.opsForValue().set(sessionKey(tokenId), loginUser, ttl);

        String userSessionKey = userSessionKey(loginUser.getUserId());
        redisTemplate.opsForSet().add(userSessionKey, tokenId);
        // 索引有效期跟着最新会话走：最坏情况是索引比会话多活一会儿，不会少活导致漏删
        redisTemplate.expire(userSessionKey, ttl);
    }

    /** 读取会话，不存在返回 null */
    public LoginUser get(String tokenId) {
        Object value = redisTemplate.opsForValue().get(sessionKey(tokenId));
        return value instanceof LoginUser loginUser ? loginUser : null;
    }

    /**
     * 用最新的用户信息刷新会话（个人中心改了姓名等展示字段后调用）。
     *
     * <p>保持原有剩余有效期不变——刷新资料不应该顺带延长登录时间。
     * 会话已过期时不做任何事，由调用方按未登录处理。
     */
    public void refreshUser(String tokenId, LoginUser loginUser) {
        Duration remaining = remainingTtl(tokenId);
        if (remaining == null) {
            log.debug("会话已失效，跳过刷新 tokenId={}", tokenId);
            return;
        }
        save(tokenId, loginUser, remaining);
    }

    /**
     * 按用户批量刷新会话里的姓名（管理员在用户管理里改了某个账号的姓名后调用）。
     *
     * <p>姓名只用于展示、不参与权限判定，因此这里是<b>就地刷新</b>而不是批量失效：
     * 没必要让这个人正在用的标签页全部掉线。部门、角色、状态这些参与判定的字段变了，
     * 走的仍然是 {@link #removeAllByUser}。
     */
    public void refreshUserNameByUser(Long userId, String realName) {
        if (userId == null || realName == null) {
            return;
        }
        for (String tokenId : sessionTokens(userId)) {
            LoginUser loginUser = get(tokenId);
            if (loginUser == null) {
                // 会话已过期，索引里的成员是脏数据，跳过即可
                continue;
            }
            loginUser.setRealName(realName);
            refreshUser(tokenId, loginUser);
        }
    }

    /** 删除单个会话（退出登录） */
    public void remove(String tokenId) {
        LoginUser loginUser = get(tokenId);
        redisTemplate.delete(sessionKey(tokenId));
        if (loginUser != null && loginUser.getUserId() != null) {
            redisTemplate.opsForSet().remove(userSessionKey(loginUser.getUserId()), tokenId);
        }
    }

    /**
     * 按用户批量删除会话（账号停用、重置密码、本人修改密码）。
     *
     * <p>返回实际删除的会话数量，调用方据此判断"是否有旧会话被踢下线"。
     */
    public int removeAllByUser(Long userId) {
        if (userId == null) {
            return 0;
        }
        int removed = 0;
        for (String tokenId : sessionTokens(userId)) {
            Boolean deleted = redisTemplate.delete(sessionKey(tokenId));
            if (Boolean.TRUE.equals(deleted)) {
                removed++;
            }
        }
        redisTemplate.delete(userSessionKey(userId));
        log.info("已按用户批量失效登录会话 userId={} 数量={}", userId, removed);
        return removed;
    }

    /** 当前令牌索引中的会话数（含已过期但索引未过期的脏数据，仅用于排查） */
    public long countUserSessions(Long userId) {
        Long size = redisTemplate.opsForSet().size(userSessionKey(userId));
        return size == null ? 0L : size;
    }

    private String sessionKey(String tokenId) {
        return SESSION_KEY_PREFIX + tokenId;
    }

    private String userSessionKey(Long userId) {
        return USER_SESSION_KEY_PREFIX + userId;
    }

    /** 某个用户当前登记的令牌集合（可能含已过期的脏数据，调用方逐个取值时按 null 跳过） */
    private Set<String> sessionTokens(Long userId) {
        Set<Object> tokenIds = redisTemplate.opsForSet().members(userSessionKey(userId));
        if (tokenIds == null || tokenIds.isEmpty()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (Object tokenId : tokenIds) {
            if (tokenId != null) {
                result.add(tokenId.toString());
            }
        }
        return result;
    }

    /** 会话剩余有效期；会话不存在或已过期返回 null */
    private Duration remainingTtl(String tokenId) {
        Long seconds = redisTemplate.getExpire(sessionKey(tokenId), TimeUnit.SECONDS);
        if (seconds == null || seconds <= 0L) {
            return null;
        }
        return Duration.ofSeconds(seconds);
    }
}
