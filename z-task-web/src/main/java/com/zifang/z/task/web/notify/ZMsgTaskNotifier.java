package com.zifang.z.task.web.notify;

import com.zifang.z.msg.client.ZMsgClient;
import com.zifang.z.msg.client.ZMsgClientFactory;
import com.zifang.z.task.core.domain.entity.Task;
import com.zifang.z.task.core.integration.notify.TaskNotifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 任务分派通知的宿主实现: 用 z-msg-client 打消息中心直发端点 (msg SPI 接入试点).
 *
 * <p>AK 走环境变量 {@code Z_MSG_CLIENT_API_KEY} (与脚本发消息同一份), 不进仓库不进日志;
 * base-url 留空即自指本进程 (aio 里 z-msg 同 JVM)。standalone z-task-admin 未装配
 * 本类时 {@link TaskNotifier} SPI 无实现, 分派通知静默跳过。
 */
@Component
@ConditionalOnProperty(name = "z.task.msg-notify.enabled", havingValue = "true", matchIfMissing = true)
public class ZMsgTaskNotifier implements TaskNotifier {

    private static final Logger log = LogManager.getLogger(ZMsgTaskNotifier.class);

    @Value("${z.msg.client.base-url:}")
    private String baseUrl;

    @Value("${z.msg.client.api-key:}")
    private String apiKey;

    @Value("${server.port:8888}")
    private String serverPort;

    private ZMsgClient client;

    @PostConstruct
    public void init() {
        String url = (baseUrl == null || baseUrl.trim().isEmpty())
                ? "http://127.0.0.1:" + serverPort
                : baseUrl.trim();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            log.warn("[z-msg-client] 未配置 z.msg.client.api-key ⇒ 任务分派通知不可用");
            return;
        }
        this.client = ZMsgClientFactory.remote(url, apiKey.trim());
        log.info("[z-msg-client] 任务分派通知能力就绪，base-url={}", url);
    }

    @Override
    public boolean isAvailable() {
        return client != null;
    }

    @Override
    public String unavailableReason() {
        return client == null ? "宿主未配置 z.msg.client.api-key（环境变量 Z_MSG_CLIENT_API_KEY）" : null;
    }

    @Override
    public void notifyTaskAssigned(Task task, String assigneeUserId, String projectName) {
        if (client == null) {
            return;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("channel", "IN_APP");
        body.put("user_id", assigneeUserId);
        String prefix = task.getProductCode() != null && !task.getProductCode().isEmpty()
                ? "【" + task.getProductCode() + "】" : "";
        body.put("subject", prefix + "新任务分派: " + task.getTitle());
        StringBuilder content = new StringBuilder();
        content.append("任务《").append(task.getTitle()).append("》已分派给你");
        if (projectName != null && !projectName.isEmpty()) {
            content.append("（项目: ").append(projectName).append("）");
        }
        if (task.getPhase() != null && !task.getPhase().isEmpty()) {
            content.append("，当前阶段: ").append(task.getPhase());
        }
        body.put("content", content.toString());
        body.put("link_url", "/workspace?tab=tasks");
        body.put("biz_type", "z-task-assign");
        body.put("idempotency_key", "z-task-assign:" + task.getId() + ":" + assigneeUserId);
        try {
            Map<String, Object> result = client.sendRaw(body, null);
            log.info("[TaskNotifier] 分派通知已发: taskId={} assignee={} result={}",
                    task.getId(), assigneeUserId, result);
        } catch (Exception e) {
            throw new IllegalStateException("z-msg 直发失败: " + e.getMessage(), e);
        }
    }
}
