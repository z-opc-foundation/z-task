package com.zifang.z.task.web.config;

import com.zifang.z.task.core.config.TaskWorkspaceProperties;
import com.zifang.z.task.web.api.TodoController;
import com.zifang.z.task.web.api.TodoCrossDomainController;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;

/**
 * z-task Web 模块自动配置入口。
 *
 * <p>⚠ {@code @ComponentScan} 白名单是**逐包枚举**的：新增 service/config 包必须同步加进来，
 * 漏了表现为 bean 找不到（启动即失败，不会静默）。
 *
 * <p>2026-11-02 随待办能力迁入，新增 {@code com.zifang.z.task.core.config} 一包
 * （{@link TaskWorkspaceProperties} —— 待办项目空间的 base-dir）；
 * 同日随待办前端搬迁，新增 {@code com.zifang.z.task.core.integration.team} 一包
 * （{@code RemoteTeamClient} —— 笔记/个人 Agent/员工搜索/群聊场景/图片上传的 z-team 反向代理）。
 *
 * <p>2026-11-29 起待办 web 面（{@code TodoController} / {@code TodoCrossDomainController}，
 * 即 {@code /api/todo/**}）**条件装配**（{@code z-task.todo-web.enabled}，默认 true）：
 * 宿主形态（z-opc aio / main-starter 内嵌本模块）里 z-team 的待办 Facade
 * （{@code com.zifang.z.team.controller.personal.TodoController}）独占 {@code /api/todo/**}
 * （派发编排 + 转发独立 z-task-admin），两边同 JVM 会 Ambiguous mapping 启动即炸
 * ⇒ 宿主 application.properties 显式 {@code z-task.todo-web.enabled=false}；
 * standalone z-task-admin 不配置 ⇒ 默认装配，行为不变。
 */
@Configuration
@ComponentScan(
        basePackages = {
                "com.zifang.z.task.web",
                "com.zifang.z.task.core.config",
                "com.zifang.z.task.core.integration.team",
                "com.zifang.z.task.core.service",
                "com.zifang.z.task.core.service.impl",
                "com.zifang.z.task.core.domain.service",
                "com.zifang.z.task.core.domain.service.impl"
        },
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {TodoController.class, TodoCrossDomainController.class}
        ),
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class
)
@EnableConfigurationProperties(TaskWorkspaceProperties.class)
public class ZTaskWebAutoConfiguration {

    /**
     * 待办 web 面（条件装配，见类注释）。独立注册绕开宿主扫描，避免与 z-team Facade 撞路径。
     */
    @Configuration
    @ConditionalOnProperty(name = "z-task.todo-web.enabled", havingValue = "true", matchIfMissing = true)
    @Import({TodoController.class, TodoCrossDomainController.class})
    static class ZTaskTodoWebAutoConfiguration {
    }

    /**
     * 板块资产自上报声明 (4A 资产台账)。实际是否上报听 z.ctc.asset.enabled
     * (z-ctc-asset-starter 装配层闸门), 本 bean 只挂声明, 缺 starter 依赖时也不受影响。
     */
    @org.springframework.context.annotation.Bean("taskAssetManifestProvider")
    public TaskAssetManifestProvider taskAssetManifestProvider() {
        return new TaskAssetManifestProvider();
    }
}
