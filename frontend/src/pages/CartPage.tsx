import React, { useEffect } from 'react';
import { useCartStore as useCart } from '../store/useCartStore';
import { useNavigate } from 'react-router-dom';
import { FaTrash, FaShoppingCart } from 'react-icons/fa';
import { formatPrice } from '../utils/formatPrice';
import { formatDate } from '../utils/formatDate';
import { useTranslation } from 'react-i18next';
import '../styles/checkout.css';

const CartPage: React.FC = () => {
  const { t } = useTranslation();
  const { cart, fetchCart, removeFromCart, getCartCount } = useCart();
  const navigate = useNavigate();

  // Đoàn có thể đã đóng hoặc hết chỗ từ lúc giỏ được nạp.
  useEffect(() => {
    fetchCart();
  }, [fetchCart]);

  const handleCheckout = (item: any) => {
    navigate(`/checkout/${item.tourId}`, {
      state: {
        // Để trang thanh toán bỏ đúng món này khỏi giỏ sau khi đặt thành công.
        cartItemId: item.id,
        tourId: item.tourId,
        tourTitle: item.tourTitle,
        guests: item.guests,
        startDate: item.startDate,
        returnDate: item.returnDate,
        totalPrice: item.price * item.guests
      }
    });
  };

  const calculateTotal = () => {
    return cart.filter((item) => !item.unavailableReason).reduce((total, item) => total + (item.price * item.guests), 0);
  };

  return (
    <div className="page page--tinted">
      <div className="container">
        <h1 className="flow-title">{t('cartPage.yourCart')}</h1>
        <p className="flow-subtitle">{t('cartPage.cartCount', { count: getCartCount() })}</p>

        {cart.length === 0 ? (
          <div className="panel empty-state">
            <FaShoppingCart aria-hidden="true" />
            <h2 className="panel-title">{t('cartPage.emptyCart')}</h2>
            <p>{t('cartPage.emptyCartDesc')}</p>
            <button type="button" onClick={() => navigate('/tours')} className="btn btn-primary">{t('cartPage.exploreNow')}</button>
          </div>
        ) : (
          <div className="flow-grid">
            <ul className="cart-list">
              {cart.map((item, index) => (
                <li key={`${item.tourId}-${item.startDate}-${index}`} className="panel cart-item">
                  <img src={item.imageUrl} alt="" />
                  <div className="cart-item__info">
                    <h2>{item.tourTitle}</h2>
                    <p>{t('cartPage.departure')}<strong>{formatDate(item.startDate)}</strong></p>
                    {item.returnDate && <p>{t('cartPage.return')}<strong>{formatDate(item.returnDate)}</strong></p>}
                    <p>{t('cartPage.guests')}<strong>{item.guests}</strong></p>
                    <p>{t('cartPage.unitPrice')}{formatPrice(item.price)}</p>
                    {item.unavailableReason && <p className="field-error">{item.unavailableReason}</p>}
                  </div>
                  <div className="cart-item__side">
                    <strong>{formatPrice(item.price * item.guests)}</strong>
                    <div className="cart-item__actions">
                      <button
                        type="button"
                        className="btn btn-secondary cart-item__remove"
                        aria-label={t('cartPage.remove')}
                        title={t('cartPage.remove')}
                        onClick={async () => {
                          if (item.id) {
                            try {
                              await removeFromCart(item.id);
                            } catch (error) {
                              console.error("Failed to remove item", error);
                            }
                          }
                        }}
                      >
                        <FaTrash aria-hidden="true" />
                      </button>
                      <button type="button" className="btn btn-cta" disabled={!!item.unavailableReason} onClick={() => handleCheckout(item)}>
                        {t('cartPage.checkout')}
                      </button>
                    </div>
                  </div>
                </li>
              ))}
            </ul>

            <aside className="panel cart-total flow-aside">
              <h2 className="panel-title">{t('cartPage.cartTotal')}</h2>
              <p>{t('cartPage.includesAll')}</p>
              <strong>{formatPrice(calculateTotal())}</strong>
              <p>{t('cartPage.taxIncluded')}</p>
            </aside>
          </div>
        )}
      </div>
    </div>
  );
};

export default CartPage;
