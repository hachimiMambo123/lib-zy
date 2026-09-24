package com.twd.doccenter.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.twd.doccenter.common.dto.PageQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置。
 *
 * <p>注意：mapper 接口统一加 {@code @Mapper} 注解，由 starter 自动扫描，
 * 不用 {@code @MapperScan} 扫整个 {@code module} 包——那样会把 service 接口一起当成 mapper 注册。
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 分页插件 + 乐观锁插件。
     *
     * <p>分页上限在服务端强制生效：{@code doc_document.version}、{@code wf_approval_instance.version}、
     * {@code wf_approval_task.version} 是乐观锁字段，更新时必须带版本号并校验影响行数。
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(PageQuery.MAX_PAGE_SIZE);
        interceptor.addInnerInterceptor(pagination);

        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }
}
