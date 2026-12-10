package dev.dong4j.zeka.eiko.dict.redis;

import dev.dong4j.zeka.starter.dict.autoconfigure.DictProperties;
import dev.dong4j.zeka.starter.dict.cache.DictionaryCache;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 公共字典使用独立的 Redis 键空间，只有消费工程明确选择 redis 时才装配。
 * @author zeka.stack.team
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = DictProperties.PREFIX, name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedisDictionaryCacheAutoConfiguration {
    /**
     * 同一公共字典库的节点共享命名空间，业务自定义缓存优先。
     * @param redis Redis 字符串客户端
     * @param properties 字典有效期配置
     * @param namespace 独立业务键空间
     * @return 公共字典缓存
     */
    @Bean
    @ConditionalOnMissingBean(DictionaryCache.class)
    @ConditionalOnProperty(prefix = DictProperties.PREFIX, name = "cache-type", havingValue = "redis")
    public DictionaryCache redisDictionaryCache(StringRedisTemplate redis, DictProperties properties,
            @Value("${zeka-stack.dict.redis.namespace:${spring.application.name:}}") String namespace) {
        return new RedisDictionaryCache(redis, namespace, properties.getCacheExpireTime());
    }
}
