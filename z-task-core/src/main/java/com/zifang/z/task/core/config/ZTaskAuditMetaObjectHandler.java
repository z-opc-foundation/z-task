package com.zifang.z.task.core.config;

import com.zifang.z.boot.datasource.starter.AuditMetaObjectHandler;
import org.springframework.stereotype.Component;

/**
 * z-task 域的 MyBatis-Plus {@code MetaObjectHandler} 实现。
 *
 * <p>背景：z-boot 的 {@link AuditMetaObjectHandler} 是**抽象基类**，只提供
 * {@code createTime}/{@code updateTime} 的填充逻辑，必须有 concrete 子类被注册成 Spring bean，
 * MyBatis-Plus 才会自动发现并应用。
 *
 * <p>⚠ **为什么 z-task 原本没有它是个隐患**：本仓 {@code application.yml} 排除了
 * {@code MybatisPlusAutoConfiguration}，而 {@code TaskMyBatisConfig} 也没有手工注入
 * GlobalConfig ⇒ 没有 handler ⇒ {@code create_time} 不会被填充。
 * 现有的 z-task 实体（Project/Task 等）大多不继承 {@code AuditDO}，用不到审计字段，
 * 所以一直没暴露；待办两表继承了审计基类且 {@code create_time} 是 {@code NOT NULL}
 * ⇒ 不补这个类，待办插入会直接报
 * {@code Column 'create_time' cannot be null}。
 *
 * <p>⚠ **不做 {@code @Primary}**（2026-11-29 实测主壳 crash 后摘除）：z-opc-main 同时
 * 内嵌 z-oss-api（{@code OssModuleDataSource} 对 {@code MetaObjectHandler} 做
 * {@code getIfAvailable}）与 z-team（其 handler 也是 {@code @Primary}），两个 primary
 * 直接 {@code NoUniqueBeanDefinitionException} 起不来。摘掉后各形态解析：
 * main/aio 里让位给 z-team 的 primary（同一 {@code AuditMetaObjectHandler} 基类，
 * 填充语义一致）；standalone z-task-admin（无 z-oss/z-team）本类是唯一候选照常生效。
 *
 * <p>2026-11-02 随待办能力迁入新增。
 *
 * @author z-task
 */
@Component
public class ZTaskAuditMetaObjectHandler extends AuditMetaObjectHandler {
}
