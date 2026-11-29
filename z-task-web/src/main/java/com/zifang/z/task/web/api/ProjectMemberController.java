package com.zifang.z.task.web.api;

import com.zifang.ctc.sso.model.UserInfo;
import com.zifang.util.core.meta.Result;
import com.zifang.z.meta.api.annotation.BizApi;
import com.zifang.z.meta.api.annotation.BizField;
import com.zifang.z.meta.api.annotation.BizParam;
import com.zifang.z.task.core.domain.entity.ProjectMember;
import com.zifang.z.task.core.service.ProjectMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目成员管理 Controller.
 * <p>
 * API 基础路径: /api/project-member
 * 所属模块: z-task-web
 * 鉴权: SsoInterceptor 自动拦截
 *
 * <p>主要端点:
 * <ul>
 *   <li>GET /api/project-member/user/projects?userId={userId} — 按用户查询所有项目 ID</li>
 *   <li>GET /api/project-member/project/user?projectId={projectId}&userId={userId} — 查询项目成员详情</li>
 *   <li>POST /api/project-member/project/user/role?projectId={projectId}&userId={userId}&role={role} — 添加项目成员</li>
 *   <li>DELETE /api/project-member/project/user?projectId={projectId}&userId={userId} — 移除项目成员</li>
 * </ul>
 */
@Tag(name = "项目成员")
@RestController("zTaskProjectMemberController")
@RequestMapping("/api/project-member")
public class ProjectMemberController {

    @Resource
    private ProjectMemberService projectMemberService;

    /**
     * 从 HttpServletRequest 中获取当前登录用户的用户名.
     *
     * @param request HTTP 请求对象
     * @return 当前用户名, 未登录时返回 null
     */
    private String userId(HttpServletRequest request) {
        UserInfo u = (UserInfo) request.getAttribute("ssoUser");
        // ⚠ 权限/归属比较用的是数字 userId（member 表、creator_id），getUsername()（登录名）永远对不上
        // ⇒ 无权限误判（2026-11-29 全链路机制 E2E 实测，与 TaskController 同款修法）
        return u != null ? u.getUserId() : null;
    }

    /**
     * 按用户查所有项目 ID.
     *
     * @param userId 用户 ID
     * @return 该用户参与的项目 ID 列表
     */
    @Operation(summary = "按用户查所有项目 ID")
    @GetMapping("/user/projects")
    @BizApi(summary = "按用户查所有项目 ID", description = "按用户查所有项目 ID.", tags = { "z-task" })
    public Result<List<Long>> projectsByUser(@RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "用户 ID", position = BizParam.Position.QUERY) String userId) {
        return Result.success(projectMemberService.getProjectIdsByUserId(userId));
    }

    /**
     * 查询项目成员详情.
     *
     * @param projectId 项目 ID
     * @param userId    用户 ID
     * @return 项目成员详情
     */
    @Operation(summary = "项目成员详情")
    @GetMapping("/project/user")
    @BizApi(summary = "查询项目成员详情", description = "查询项目成员详情.", tags = { "z-task" })
    public Result<ProjectMember> getMember(@RequestParam @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "项目 ID", position = BizParam.Position.QUERY) Long projectId, @RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "用户 ID", position = BizParam.Position.QUERY) String userId) {
        return Result.success(projectMemberService.getMember(projectId, userId));
    }

    /**
     * 添加项目成员.
     *
     * @param projectId 项目 ID
     * @param userId    用户 ID
     * @param role      角色
     * @return 是否添加成功
     */
    @Operation(summary = "添加项目成员")
    @PostMapping("/project/user/role")
    @BizApi(summary = "添加项目成员", description = "添加项目成员.", tags = { "z-task" })
    public Result<Boolean> add(@RequestParam @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "项目 ID", position = BizParam.Position.QUERY) Long projectId,
                               @RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "用户 ID", position = BizParam.Position.QUERY) String userId,
                               @RequestParam @BizParam(name = "role", type = BizField.FieldType.INTEGER, description = "角色", position = BizParam.Position.QUERY) Integer role) {
        return Result.success(projectMemberService.addMember(projectId, userId, role));
    }

    /**
     * 移除项目成员.
     *
     * @param projectId 项目 ID
     * @param userId    用户 ID
     * @return 是否移除成功
     */
    @Operation(summary = "移除项目成员")
    @DeleteMapping("/project/user")
    @BizApi(summary = "移除项目成员", description = "移除项目成员.", tags = { "z-task" })
    public Result<Boolean> remove(@RequestParam @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "项目 ID", position = BizParam.Position.QUERY) Long projectId, @RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "用户 ID", position = BizParam.Position.QUERY) String userId) {
        return Result.success(projectMemberService.removeMember(projectId, userId));
    }
}



