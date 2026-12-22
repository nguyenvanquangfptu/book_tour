package myproject.booking_tour.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.TimeUnit;

/**
 * Cache trong bo nho cua chinh ung dung. Chi dung khi backend chay MOT instance:
 * tu hai instance tro len, @CacheEvict o may nay khong xoa duoc cache o may kia.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String TOUR_OPTIONS = "tourOptions";
    public static final String POPULAR_DESTINATIONS = "popularDestinations";

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(TOUR_OPTIONS, POPULAR_DESTINATIONS);
    }

    // popularDestinations phu thuoc ca du lieu khong di qua @CacheEvict (don dat
    // tour), nen van can han song 1 gio.
    @Scheduled(fixedRate = 1, initialDelay = 1, timeUnit = TimeUnit.HOURS)
    public void expireCaches() {
        CacheManager manager = cacheManager();
        manager.getCacheNames().forEach(name -> manager.getCache(name).clear());
    }
}
