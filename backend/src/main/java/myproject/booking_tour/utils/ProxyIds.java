package myproject.booking_tour.utils;

import org.hibernate.proxy.HibernateProxy;
import org.hibernate.proxy.LazyInitializer;

import java.util.function.Function;

/**
 * Lay id cua mot quan he LAZY ma khong bao gio nap no.
 *
 * Goi thang getId() tren proxy thuong cung khong nap gi - CHO TOI KHI proxy do
 * da thu nap mot lan va that bai vi dong kia bi xoa mem. Tu luc ay getId() cung
 * nem EntityNotFoundException. Hai don cua cung mot tour da xoa dung chung mot
 * proxy, nen don dau doc duoc con don thu hai thi khong.
 */
public final class ProxyIds {

    private ProxyIds() {
    }

    public static <T> Long idOf(T entity, Function<T, Long> getId) {
        if (entity == null) {
            return null;
        }
        LazyInitializer initializer = HibernateProxy.extractLazyInitializer(entity);
        return initializer != null ? (Long) initializer.getInternalIdentifier() : getId.apply(entity);
    }
}
