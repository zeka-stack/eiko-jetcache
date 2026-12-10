package dev.dong4j.zeka.eiko.dict.redis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.dong4j.zeka.starter.dict.cache.DictionaryCache;
import dev.dong4j.zeka.starter.dict.entity.po.DictionaryValue;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.Assert;

/**
 * 一个公共字典类型对应一个带有效期的 Redis 字符串。读和回填失败时由服务查库；
 * 主动刷新、清理传播失效错误，避免管理接口误报成功。
 */
@Slf4j
final class RedisDictionaryCache implements DictionaryCache {
    /** 读回时保留列表元素的具体类型。 */
    private static final TypeReference<List<DictionaryValue>> VALUES = new TypeReference<>() {};
    /** 键与 JSON 均按字符串存储。 */
    private final StringRedisTemplate redis;
    /** 持久化对象保留 SQL NULL，独立于 Servlet 输出空值和枚举的展示设置。 */
    private static final ObjectMapper JSON = new ObjectMapper();
    /** 当前应用的公共字典键空间。 */
    private final String prefix;
    /** 业务字典配置的写入有效期。 */
    private final Duration ttl;

    RedisDictionaryCache(StringRedisTemplate redis, String namespace, long seconds) {
        // 前缀会用于 SCAN MATCH，限制为字面量，避免不同应用间的模式匹配。
        Assert.isTrue(namespace.matches("[a-zA-Z0-9._-]+"), "Public dictionary Redis namespace must match [a-zA-Z0-9._-]+");
        Assert.isTrue(seconds > 0, "Dictionary Redis TTL must be positive");
        this.prefix = "zeka:dict:public:" + namespace + ":";
        this.redis = redis;
        this.ttl = Duration.ofSeconds(seconds);
    }

    @Override
    public boolean publicEntriesOnly() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    /** 只有当前类型下的公共行才可共享，其他调用方直接使用缓存接口也必须遵守此约定。 */
    @Override
    public void put(String typeCode, List<DictionaryValue> values) {
        for (DictionaryValue value : values) {
            boolean shared = (value.getTenantId() == null && value.getClientId() == null)
                || ("0".equals(value.getTenantId()) && "default".equals(value.getClientId()));
            Assert.isTrue(shared && typeCode.equals(value.getTypeCode()), "Expected public dictionary values of the same type");
        }
        try {
            redis.opsForValue().set(prefix + typeCode, JSON.writeValueAsString(values), ttl);
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("公共字典缓存回填失败，type={}，原因={}", typeCode, e.toString());
        }
    }

    /** null 表示缓存未命中，也用于 Redis 暂时不可用时触发相同的 MySQL 查询。 */
    @Override
    public List<DictionaryValue> get(String typeCode) {
        try {
            String data = redis.opsForValue().get(prefix + typeCode);
            return data == null ? null : JSON.readValue(data, VALUES);
        } catch (DataAccessException | JsonProcessingException e) {
            log.warn("公共字典缓存读取失败，回源数据库，type={}，原因={}", typeCode, e.toString());
            return null;
        }
    }

    @Override
    public void remove(String typeCode) {
        redis.delete(prefix + typeCode);
    }

    /** 清理只扫描本应用的公共字典前缀，不操作 Redis 中的其他业务键。 */
    @Override
    public void clear() {
        try (Cursor<String> keys = keys()) {
            keys.forEachRemaining(redis::delete);
        }
    }

    @Override
    public void putAll(Map<String, List<DictionaryValue>> allData) {
        allData.forEach(this::put);
    }

    @Override
    public Map<String, List<DictionaryValue>> getAll() {
        Map<String, List<DictionaryValue>> result = new LinkedHashMap<>();
        try (Cursor<String> keys = keys()) {
            keys.forEachRemaining(key -> {
                String type = key.substring(prefix.length());
                List<DictionaryValue> values = get(type);
                if (values != null) {
                    result.put(type, values);
                }
            });
        }
        return result;
    }

    private Cursor<String> keys() {
        return redis.scan(ScanOptions.scanOptions().match(prefix + "*").count(100).build());
    }
}
