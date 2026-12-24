package com.krikbuzz.krikbuzz_api.config;
import com.krikbuzz.krikbuzz_api.realtime.LiveSocketHandler; import org.springframework.context.annotation.Configuration; import org.springframework.web.socket.config.annotation.*;
@Configuration @EnableWebSocket public class WebSocketConfig implements WebSocketConfigurer {
 private final LiveSocketHandler handler; public WebSocketConfig(LiveSocketHandler h){handler=h;}
 public void registerWebSocketHandlers(WebSocketHandlerRegistry r){r.addHandler(handler,"/ws").setAllowedOriginPatterns("*");}
}
