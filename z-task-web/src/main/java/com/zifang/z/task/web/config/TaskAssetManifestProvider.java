package com.zifang.z.task.web.config;

import com.zifang.ctc.common.spi.asset.AssetDataField;
import com.zifang.ctc.common.spi.asset.AssetDataObject;
import com.zifang.ctc.common.spi.asset.AssetManifestProvider;
import com.zifang.ctc.common.spi.asset.AssetMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * z-task 板块资产自上报 Provider: 向 4A 中心 (z-ctc) 申报「本板块有啥」.
 *
 * <p>菜单 2 条 (平台组 + 产品任务入口), 接口按前缀从宿主 MVC 自动发现
 * (TaskAssetManifestProvider 不手抄), 数据对象登记 z_task_task / z_task_project
 * 两个核心客体 (数据权限用)。
 *
 * <p>上报行为本身由 z-ctc-asset-starter 的装配层接管 ({@code z.ctc.asset.enabled=true}
 * 才启动); 本 bean 只提供声明, 两侧任缺其一都安静不动作。
 */
public class TaskAssetManifestProvider implements AssetManifestProvider {

    @Override
    public String domainCode() {
        return "z-task";
    }

    @Override
    public String appName() {
        return "任务平台";
    }

    @Override
    public List<AssetMenu> menus() {
        List<AssetMenu> menus = new ArrayList<>();
        menus.add(new AssetMenu("task-root", "任务平台", null, null, 10));
        menus.add(new AssetMenu("task-product-tasks", "产品任务", "task-root", "/workspace?tab=tasks", 1));
        return menus;
    }

    @Override
    public List<AssetDataObject> dataObjects() {
        List<AssetDataObject> objects = new ArrayList<>();

        AssetDataObject task = new AssetDataObject("z_task_task", "任务", "全链路任务主表 (大 task / 产品 task 父子结构)");
        task.getFields().add(new AssetDataField("id", "任务 ID", "number"));
        task.getFields().add(new AssetDataField("project_id", "所属项目 ID", "number"));
        task.getFields().add(new AssetDataField("parent_task_id", "父任务 ID", "number"));
        task.getFields().add(new AssetDataField("product_code", "产品编码", "string"));
        task.getFields().add(new AssetDataField("title", "标题", "string"));
        task.getFields().add(new AssetDataField("phase", "阶段 (DESIGN/DEV/AI_DELIVERY/RELEASE/TEST)", "string"));
        task.getFields().add(new AssetDataField("assignee_id", "负责人 ID", "number"));
        task.getFields().add(new AssetDataField("status", "状态", "string"));
        objects.add(task);

        AssetDataObject project = new AssetDataObject("z_task_project", "任务项目", "任务项目空间");
        project.getFields().add(new AssetDataField("id", "项目 ID", "number"));
        project.getFields().add(new AssetDataField("name", "项目名", "string"));
        project.getFields().add(new AssetDataField("owner_id", "所有者 ID", "number"));
        project.getFields().add(new AssetDataField("status", "状态", "string"));
        objects.add(project);

        return objects;
    }

    @Override
    public List<String> apiPrefixes() {
        return List.of(
                "/api/task", "/api/project", "/api/board", "/api/task-list",
                "/api/label", "/api/task-label", "/api/project-member",
                "/api/sync-user", "/api/todo");
    }
}
