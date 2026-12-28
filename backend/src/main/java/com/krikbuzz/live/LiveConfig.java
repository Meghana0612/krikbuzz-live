package com.krikbuzz.live;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
public class LiveConfig {

    @Bean
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
    Publisher localPublisher(Hub hub) {
        return hub::deliver;
    }

    @Bean
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
    Publisher redisPublisher(StringRedisTemplate redis) {
        return (matchId, seq, json) -> redis.convertAndSend("kb:" + matchId, seq + "\n" + json);
    }

    @Bean
    @ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
    RedisMessageListenerContainer redisListener(RedisConnectionFactory factory, Hub hub) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener((message, pattern) -> {
            String channel = new String(message.getChannel(), StandardCharsets.UTF_8);
            String[] body = new String(message.getBody(), StandardCharsets.UTF_8).split("\n", 2);
            hub.deliver(channel.substring(3), Long.parseLong(body[0]), body[1]);
        }, new PatternTopic("kb:*"));
        return container;
    }
}
