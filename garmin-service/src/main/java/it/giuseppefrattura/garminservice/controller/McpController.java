package it.giuseppefrattura.garminservice.controller;

import it.giuseppefrattura.garminservice.service.McpServerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST / JSON-RPC 2.0 entrypoint for the integrated MCP server.
 */
@RestController
@RequestMapping("/api/mcp")
public class McpController {

    private final McpServerService mcpService;
    private final boolean enabled;

    @Autowired
    public McpController(
            McpServerService mcpService,
            @Value("${garmin.mcp.enabled:true}") boolean enabled) {
        this.mcpService = mcpService;
        this.enabled = enabled;
    }

    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        return ResponseEntity.ok(Map.of(
                "enabled", enabled,
                "endpoint", "/api/mcp",
                "protocolVersion", McpServerService.PROTOCOL_VERSION,
                "tools", mcpService.listTools()
        ));
    }

    @PostMapping
    public ResponseEntity<Object> handleRpc(@RequestBody Map<String, Object> request) {
        if (!enabled) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "error", "detail", "MCP server is disabled on this instance."));
        }
        if (request != null && request.get("method") instanceof String m && m.startsWith("notifications/")) {
            return ResponseEntity.accepted().build();
        }
        return ResponseEntity.ok(mcpService.handleRpc(request));
    }
}
