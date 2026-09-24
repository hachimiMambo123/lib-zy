package com.twd.doccenter.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口权限校验注解。
 *
 * <p>取值与 {@code sys_menu.permission_code} 对齐，前端按钮显隐用同一套标识——
 * 前端隐藏只是体验，真正的拦截在服务端由 {@link JwtAuthInterceptor} 完成。
 *
 * <p>可以标多个标识，语义是"<b>任一命中即通过</b>"：典型场景是通用文件上传同时服务于
 * 上传初版（{@code doc:document:uploadInitial}）与上传新版本（{@code doc:document:uploadVersion}），
 * 两个按钮对应两个权限标识，但走同一个上传接口。
 *
 * <p>系统超管（{@code sys_user.is_admin = 1}）跳过校验。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

    /** 需要的权限标识（任一命中即通过），如 {@code system:user:list} */
    String[] value();
}
