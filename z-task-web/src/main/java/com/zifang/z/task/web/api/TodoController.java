package com.zifang.z.task.web.api;

import com.zifang.ctc.sso.model.UserInfo;
import com.zifang.util.core.lang.NumberUtil;
import com.zifang.util.core.lang.StringUtil;
import com.zifang.util.core.meta.BaseStatusCode;
import com.zifang.util.core.meta.Result;
import com.zifang.z.meta.api.annotation.BizApi;
import com.zifang.z.meta.api.annotation.BizField;
import com.zifang.z.meta.api.annotation.BizParam;
import com.zifang.z.task.core.domain.entity.TodoItem;
import com.zifang.z.task.core.domain.entity.TodoProject;
import com.zifang.z.task.core.service.TodoItemService;
import com.zifang.z.task.core.service.TodoProjectService;
import com.zifang.z.task.core.service.TodoSpaceService;
import com.zifang.z.task.core.service.dto.TodoProjectBundle;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 待办 REST 接口：项目（{@code /api/todo/projects}）+ 事项（{@code /api/todo/items}）。
 *
 * <p>提供项目 CRUD、事项全生命周期管理、批量调整排序、成员协作、项目空间文件读写。
 *
 * <h3>鉴权</h3>
 * 用户 id 取自 SSO（{@code request.getAttribute("ssoUser")}），
 * 与 z-task 其余端点（{@code ProjectController}）同一口径。
 * 同时兼容 {@code ?token=} 入参 —— z-team 侧的代理与存量前端会带这个参数。
 *
 * <p>2026-11-02 自 z-team 迁入（原 {@code com.zifang.z.team.controller.personal.TodoController}）。
 * 路径与请求体**逐字保持**，使 z-team 侧代理可以零改写转发、存量前端零改动。
 *
 * <p>⚠ **待办 → Agent 派发不在这里**：派发要开 z-team 的个人 Agent 会话，
 * 那是 z-team 的独有能力，留在 z-team 侧并反向调用本模块的
 * {@code /items/{id}/dispatch-agent} 系列端点完成绑定。
 *
 * @author z-task
 * @since 1.0.0
 */
@RestController("zTaskTodoController")
@RequestMapping("/api/todo")
public class TodoController {

    @Resource
    private TodoProjectService todoProjectService;

    @Resource
    private TodoItemService todoItemService;

    /** 项目空间文件服务（{base-dir}/todo/{projectId}） */
    @Resource
    private TodoSpaceService todoSpaceService;

    // ──── 鉴权辅助 ────

    /**
     * 解析当前用户 id。
     *
     * <p>优先用 SSO 注入的 {@code ssoUser}；SsoInterceptor 放过某些路径时
     * 回退到 {@code ?token=} 参数（z-team 代理与存量前端会带）。
     */
    private String userId(HttpServletRequest request, String token) {
        UserInfo u = (UserInfo) request.getAttribute("ssoUser");
        if (u != null && u.getUserId() != null && !u.getUserId().trim().isEmpty()) {
            return u.getUserId();
        }
        if (token != null && !token.trim().isEmpty()) {
            return token.trim();
        }
        return null;
    }

    private String requireUserId(HttpServletRequest request, String token) {
        String uid = userId(request, token);
        if (uid == null || uid.trim().isEmpty()) {
            throw new IllegalArgumentException("未登录：请通过平台 Cookie/SSO 访问");
        }
        return uid;
    }


    private static Long longOrNull(Object value) {
        return NumberUtil.toLongOrNull(value);
    }

    private static Integer intOrNull(Object value) {
        return NumberUtil.toIntOrNull(value);
    }

    // ──── 项目 ────

    @GetMapping("/projects")
    @BizApi(summary = "listProjects", description = "", tags = { "z-task" })
    public Result<TodoProjectBundle> listProjects(
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        return Result.success(
                todoProjectService.listBundle(requireUserId(request, token)));
    }

    @PostMapping("/projects")
    @BizApi(summary = "createProject", description = "", tags = { "z-task" })
    public Result<TodoProject> createProject(
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoProjectService.create(
                    requireUserId(request, token),
                    StringUtil.toString(body.get("title")),
                    StringUtil.toString(body.get("icon")),
                    StringUtil.toString(body.get("visibility"))));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @GetMapping("/projects/{id}")
    @BizApi(summary = "getProject", description = "", tags = { "z-task" })
    public Result<TodoProject> getProject(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoProjectService.requireVisible(requireUserId(request, token), id));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PutMapping("/projects/{id}")
    @BizApi(summary = "updateProject", description = "", tags = { "z-task" })
    public Result<TodoProject> updateProject(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            Integer sortOrder = intOrNull(body.get("sortOrder"));
            // extraInfo（项目空间扩展信息 JSON，当前承载看板列配置）必须读出来，
            // 否则前端传了被静默丢弃，保存列配置永远不生效。
            return Result.success(todoProjectService.update(
                    requireUserId(request, token), id,
                    StringUtil.toString(body.get("title")),
                    StringUtil.toString(body.get("icon")),
                    StringUtil.toString(body.get("description")),
                    StringUtil.toString(body.get("visibility")),
                    sortOrder,
                    StringUtil.toString(body.get("extraInfo"))));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @DeleteMapping("/projects/{id}")
    @BizApi(summary = "deleteProject", description = "", tags = { "z-task" })
    public Result<Boolean> deleteProject(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            todoProjectService.delete(requireUserId(request, token), id);
            return Result.success(true);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/projects/{id}/members")
    @BizApi(summary = "addMember", description = "", tags = { "z-task" })
    public Result<TodoProject> addMember(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoProjectService.addMember(
                    requireUserId(request, token), id,
                    StringUtil.toString(body.get("userId")),
                    StringUtil.toString(body.get("userName"))));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @DeleteMapping("/projects/{id}/members/{userId}")
    @BizApi(summary = "removeMember", description = "", tags = { "z-task" })
    public Result<TodoProject> removeMember(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @PathVariable @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.PATH) String userId,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoProjectService.removeMember(
                    requireUserId(request, token), id, userId));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    // ──── 事项 ────

    @GetMapping("/items")
    @BizApi(summary = "listItems", description = "", tags = { "z-task" })
    public Result<List<TodoItem>> listItems(
            @RequestParam(required = false, defaultValue = "all")
            @BizParam(name = "view", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String view,
            @RequestParam(required = false)
            @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.QUERY) Long projectId,
            @RequestParam(required = false)
            @BizParam(name = "status", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String status,
            @RequestParam(required = false)
            @BizParam(name = "keyword", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String keyword,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        return Result.success(todoItemService.list(
                requireUserId(request, token),
                view, projectId, status, keyword));
    }

    @PostMapping("/items")
    @BizApi(summary = "createItem", description = "", tags = { "z-task" })
    public Result<TodoItem> createItem(
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoItemService.create(
                    requireUserId(request, token),
                    longOrNull(body.get("projectId")),
                    StringUtil.toString(body.get("title")),
                    StringUtil.toString(body.get("detail")),
                    StringUtil.toString(body.get("priority")),
                    StringUtil.toString(body.get("dueDate")),
                    StringUtil.toString(body.get("assigneeUserId")),
                    body.get("tags"),
                    body.get("links"),
                    longOrNull(body.get("parentId"))));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PutMapping("/items/{id}")
    @BizApi(summary = "updateItem", description = "", tags = { "z-task" })
    public Result<TodoItem> updateItem(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoItemService.update(
                    requireUserId(request, token), id,
                    StringUtil.toString(body.get("title")),
                    StringUtil.toString(body.get("detail")),
                    StringUtil.toString(body.get("priority")),
                    StringUtil.toString(body.get("dueDate")),
                    StringUtil.toString(body.get("status")),
                    StringUtil.toString(body.get("assigneeUserId")),
                    body.get("tags"),
                    body.get("links"),
                    longOrNull(body.get("projectId"))));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/items/{id}/complete")
    @BizApi(summary = "completeItem", description = "", tags = { "z-task" })
    public Result<TodoItem> completeItem(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody(required = false)
            @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String result = body == null ? null : StringUtil.toString(body.get("result"));
            return Result.success(todoItemService.complete(
                    requireUserId(request, token), id, result));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/items/{id}/reopen")
    @BizApi(summary = "reopenItem", description = "", tags = { "z-task" })
    public Result<TodoItem> reopenItem(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoItemService.reopen(
                    requireUserId(request, token), id));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/items/{id}/reorder")
    @BizApi(summary = "reorderItem", description = "", tags = { "z-task" })
    public Result<TodoItem> reorderItem(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody(required = false)
            @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            Integer sortOrder = body == null ? null : intOrNull(body.get("sortOrder"));
            Long projectId = body == null ? null : longOrNull(body.get("projectId"));
            return Result.success(todoItemService.reorder(
                    requireUserId(request, token), id, sortOrder, projectId));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/items/reorder-batch")
    @SuppressWarnings("unchecked")
    @BizApi(summary = "reorderItemsBatch", description = "", tags = { "z-task" })
    public Result<Boolean> reorderItemsBatch(
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        Object raw = body == null ? null : body.get("updates");
        if (!(raw instanceof List)) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, "updates 不能为空");
        }
        try {
            todoItemService.reorderBatch(
                    requireUserId(request, token),
                    (List<Map<String, Object>>) raw);
            return Result.success(true);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/projects/reorder-batch")
    @SuppressWarnings("unchecked")
    @BizApi(summary = "reorderProjectsBatch", description = "", tags = { "z-task" })
    public Result<Boolean> reorderProjectsBatch(
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        Object raw = body == null ? null : body.get("updates");
        if (!(raw instanceof List)) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, "updates 不能为空");
        }
        try {
            todoProjectService.reorderBatch(
                    requireUserId(request, token),
                    (List<Map<String, Object>>) raw);
            return Result.success(true);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @DeleteMapping("/items/{id}")
    @BizApi(summary = "deleteItem", description = "", tags = { "z-task" })
    public Result<Boolean> deleteItem(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            todoItemService.delete(requireUserId(request, token), id);
            return Result.success(true);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    // ──── 待办 → Agent 派发的绑定动作（由 z-team 侧调用） ────
    //
    // 派发流程本身在 z-team（要开个人 Agent 会话），但「把 agentId/agentSessionId
    // 写回事项」这一步必须落到 z-task —— 事项在那儿。
    // ⇒ z-team 侧派发成功后回调这两个端点完成绑定。

    @PostMapping("/items/{id}/dispatch-agent")
    @BizApi(summary = "markDispatched", description = "", tags = { "z-task" })
    public Result<TodoItem> markDispatched(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            Long agentId = body == null ? null : longOrNull(body.get("agentId"));
            Long sessionId = body == null ? null : longOrNull(body.get("agentSessionId"));
            return Result.success(todoItemService.markDispatched(
                    requireUserId(request, token), id, agentId, sessionId));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/items/{id}/undispatch-agent")
    @BizApi(summary = "clearDispatch", description = "", tags = { "z-task" })
    public Result<TodoItem> clearDispatch(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            return Result.success(todoItemService.clearDispatch(
                    requireUserId(request, token), id));
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    // ──── 项目空间（项目 = 服务器上一个文件夹） ────

    @GetMapping("/projects/{id}/space/tree")
    @BizApi(summary = "spaceTree", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> spaceTree(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam(required = false, defaultValue = "3")
            @BizParam(name = "depth", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.QUERY) int depth,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            TodoProject project = todoProjectService.requireVisible(uid, id);
            List<Map<String, Object>> entries = todoSpaceService.tree(id, depth);
            Map<String, Object> out = new HashMap<>();
            out.put("spaceId", id);
            out.put("title", project.getTitle());
            out.put("entries", entries);
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @GetMapping("/projects/{id}/space/file")
    @BizApi(summary = "readSpaceFile", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> readSpaceFile(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam @BizParam(name = "path", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String path,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            todoProjectService.requireVisible(uid, id);
            Map<String, Object> out = new HashMap<>();
            out.put("path", path);
            out.put("content", todoSpaceService.read(id, path));
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PutMapping("/projects/{id}/space/file")
    @BizApi(summary = "writeSpaceFile", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> writeSpaceFile(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            todoProjectService.requireVisible(uid, id);
            String path = StringUtil.toString(body.get("path"));
            if (path == null || path.trim().isEmpty()) {
                return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, "path 不能为空");
            }
            boolean append = body.get("append") != null
                    && Boolean.parseBoolean(String.valueOf(body.get("append")));
            String saved = todoSpaceService.write(id, path, StringUtil.toString(body.get("content")), append);
            Map<String, Object> out = new HashMap<>();
            out.put("path", saved);
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @PostMapping("/projects/{id}/space/dir")
    @BizApi(summary = "mkdirSpace", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> mkdirSpace(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestBody @BizParam(name = "body", type = BizField.FieldType.JSON, description = "", position = BizParam.Position.BODY) Map<String, Object> body,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            todoProjectService.requireVisible(uid, id);
            String path = StringUtil.toString(body.get("path"));
            if (path == null || path.trim().isEmpty()) {
                return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, "path 不能为空");
            }
            String created = todoSpaceService.mkdir(id, path);
            Map<String, Object> out = new HashMap<>();
            out.put("path", created);
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @DeleteMapping("/projects/{id}/space/file")
    @BizApi(summary = "deleteSpaceFile", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> deleteSpaceFile(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam @BizParam(name = "path", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String path,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            todoProjectService.requireVisible(uid, id);
            boolean deleted = todoSpaceService.delete(id, path);
            Map<String, Object> out = new HashMap<>();
            out.put("path", path);
            out.put("deleted", deleted);
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }

    @GetMapping("/projects/{id}/space/search")
    @BizApi(summary = "searchSpace", description = "", tags = { "z-task" })
    public Result<Map<String, Object>> searchSpace(
            @PathVariable @BizParam(name = "id", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.PATH) Long id,
            @RequestParam @BizParam(name = "keyword", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String keyword,
            @RequestParam(required = false, defaultValue = "20")
            @BizParam(name = "limit", type = BizField.FieldType.INTEGER, description = "", position = BizParam.Position.QUERY) int limit,
            @RequestParam(required = false, defaultValue = "")
            @BizParam(name = "token", type = BizField.FieldType.STRING, description = "", position = BizParam.Position.QUERY) String token,
            HttpServletRequest request) {
        try {
            String uid = requireUserId(request, token);
            todoProjectService.requireVisible(uid, id);
            List<Map<String, Object>> hits = todoSpaceService.search(id, keyword, limit);
            Map<String, Object> out = new HashMap<>();
            out.put("keyword", keyword);
            out.put("count", hits.size());
            out.put("hits", hits);
            return Result.success(out);
        } catch (IllegalArgumentException e) {
            return Result.error(BaseStatusCode.PARAM_VALID_EXCEPTION, e.getMessage());
        }
    }
}



