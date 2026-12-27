package myproject.booking_tour.config;

import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;

import static org.junit.jupiter.api.Assertions.assertNull;

class CacheConfigTest {

    @Test
    void expireCaches_ShouldClearEveryCache() {
        CacheConfig config = new CacheConfig();
        // Ngoai Spring, moi lan goi cacheManager() tao mot manager moi, nen giu mot ban.
        var manager = config.cacheManager();
        CacheConfig fixed = new CacheConfig() {
            @Override
            public org.springframework.cache.CacheManager cacheManager() {
                return manager;
            }
        };
        Cache options = manager.getCache(CacheConfig.TOUR_OPTIONS);
        Cache destinations = manager.getCache(CacheConfig.POPULAR_DESTINATIONS);
        options.put("k", "v");
        destinations.put(5, "v");

        fixed.expireCaches();

        assertNull(options.get("k"));
        assertNull(destinations.get(5));
    }
}
