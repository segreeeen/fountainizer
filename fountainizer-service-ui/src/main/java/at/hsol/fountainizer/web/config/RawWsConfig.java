package at.hsol.fountainizer.web.config;

import at.hsol.fountainizer.web.controller.DocumentWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;


@Configuration
@EnableWebSocket
public class RawWsConfig implements WebSocketConfigurer {

    private final WebSocketHandler documentWebSocketHandler;
    private final DocHandshakeInterceptor docHandshakeInterceptor;

    public RawWsConfig(
            DocumentWebSocketHandler documentWebSocketHandler,
            DocHandshakeInterceptor docHandshakeInterceptor
    ) {
        this.documentWebSocketHandler = documentWebSocketHandler;
        this.docHandshakeInterceptor = docHandshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(documentWebSocketHandler, "/ws")
                .addInterceptors(docHandshakeInterceptor)
                .setAllowedOrigins("*");


    }
}

