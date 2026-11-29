package at.hsol.fountainizer.web.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Component
public class DocHandshakeInterceptor implements HandshakeInterceptor {
    private static final Logger log = LoggerFactory.getLogger(DocHandshakeInterceptor.class);

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {

        String rawQuery = request.getURI().getRawQuery();
        String docIdStr = getQueryParam(rawQuery, "docId");
        log.info("WS handshake: uri={}, rawQuery={}, docId={}", request.getURI(), rawQuery, docIdStr);

        if (docIdStr == null || docIdStr.isBlank()) return false;

        try {
            UUID docId = UUID.fromString(docIdStr);
            attributes.put("docId", docId);
            return true;
        } catch (IllegalArgumentException e) {
            log.warn("WS handshake rejected: invalid UUID {}", docIdStr);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                              ServerHttpResponse response,
                              WebSocketHandler wsHandler,
                              Exception exception) {
        // no-op
    }

    private static String getQueryParam(String rawQuery, String key) {
        if (rawQuery == null || rawQuery.isBlank()) return null;
        for (String part : rawQuery.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) {
                return URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
