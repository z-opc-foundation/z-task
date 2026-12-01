package com.zifang.z.task.admin.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/**
 * standalone 形态的事务管理器。
 *
 * <p>本仓 application.yml 显式排除了 {@code DataSourceAutoConfiguration} /
 * {@code DataSourceTransactionManagerAutoConfiguration}（数据源与 SqlSessionFactory 由
 * z-task-web 的 {@code TaskMyBatisConfig} 手工装配，走 {@code z.base.db.task.*}）。
 * 排掉自动装配的同时也把事务管理器一并排掉了 ⇒ standalone 形态下没有任何
 * {@link PlatformTransactionManager} bean。
 *
 * <p>z-task-core 1.0.2 起 {@code TaskServiceImpl} 注入 {@code PlatformTransactionManager}
 * （required=true，且发布审批闸门要用它开 REQUIRES_NEW 独立事务）⇒ standalone 形态
 * 启动即崩：{@code Field transactionManager ... required a bean of type
 * 'PlatformTransactionManager' that could not be found}。
 *
 * <p>这里补一个绑在 {@code dataSourceTask} 上的事务管理器：必须绑同一个数据源，
 * 否则事务里的 mapper SQL 走 sqlSessionFactoryTask（→ dataSourceTask）而事务本身
 * 管的是另一个连接池 ⇒ 事务形同虚设。
 *
 * <p>⚠ 本类只在 standalone（z-task-admin）形态生效：宿主形态（z-opc）自带事务管理器，
 * 不经过本模块，故不受影响。
 */
@Configuration
public class TaskTransactionManagerConfig {

    @Bean("transactionManagerTask")
    public PlatformTransactionManager transactionManagerTask(
            @Qualifier("dataSourceTask") DataSource dataSourceTask) {
        return new DataSourceTransactionManager(dataSourceTask);
    }
}
