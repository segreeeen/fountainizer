package at.hsol.fountainizer.web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

@Configuration
public class WebSocketContainerConfig {

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();

        // choose your size (example: 10 MB)
        int size = 10 * 1024 * 1024;

        container.setMaxTextMessageBufferSize(size);
        container.setMaxBinaryMessageBufferSize(size);

        // optional: limits for partial messages (if used)
        container.setMaxSessionIdleTimeout(0L); // 0 = no timeout (optional)
        return container;
    }
}
