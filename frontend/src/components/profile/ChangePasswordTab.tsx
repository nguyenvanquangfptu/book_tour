import React, { useState } from 'react';
import { FaEye, FaEyeSlash } from 'react-icons/fa';
import { UserService } from '../../services/UserService';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import Swal from 'sweetalert2';
import { useAuthStore } from '../../store/useAuthStore';
import { useTranslation } from 'react-i18next';

interface ChangePasswordTabProps {
  setMessage: (msg: { text: string; type: string }) => void;
}

const ChangePasswordTab: React.FC<ChangePasswordTabProps> = ({ setMessage }) => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [passwords, setPasswords] = useState({ oldPassword: '', newPassword: '', confirmPassword: '' });
  const [showOldPass, setShowOldPass] = useState(false);
  const [showNewPass, setShowNewPass] = useState(false);
  const [showConfirmPass, setShowConfirmPass] = useState(false);

  const changePasswordMutation = useMutation({
    mutationFn: (data: any) => UserService.changePassword(data),
    onSuccess: async () => {
      // Backend thu hồi mọi phiên, kể cả phiên này. Đưa thẳng về trang đăng nhập
      // thay vì để khách bị đẩy ra bất ngờ khi access token hết hạn sau 15 phút.
      await Swal.fire({
        icon: 'success',
        title: t('profile.password.successMsg'),
        text: t('profile.password.signInAgain'),
        confirmButtonColor: 'var(--primary)',
      });
      useAuthStore.getState().logout();
      navigate('/login');
    },
    onError: (error: any) => {
      setMessage({ text: error.response?.data?.message || t('profile.password.errorMsg'), type: 'error' });
    }
  });

  const handlePasswordSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (passwords.newPassword.length < 8) {
      setMessage({ text: 'Mật khẩu mới phải có ít nhất 8 ký tự!', type: 'error' });
      return;
    }
    if (passwords.newPassword !== passwords.confirmPassword) {
      setMessage({ text: t('profile.password.notMatch'), type: 'error' });
      return;
    }
    changePasswordMutation.mutate(passwords);
  };

  const isPasswordShort = passwords.newPassword.length > 0 && passwords.newPassword.length < 8;
  const isPasswordMismatch = passwords.confirmPassword.length > 0 && passwords.newPassword !== passwords.confirmPassword;
  const isFormInvalid = isPasswordShort || isPasswordMismatch;

  const fields = [
    { key: 'oldPassword', label: t('profile.password.currentPass'), show: showOldPass, toggle: () => setShowOldPass(!showOldPass), error: '' },
    { key: 'newPassword', label: t('profile.password.newPass'), show: showNewPass, toggle: () => setShowNewPass(!showNewPass), error: isPasswordShort ? 'Mật khẩu phải có ít nhất 8 ký tự.' : '' },
    { key: 'confirmPassword', label: t('profile.password.confirmPass'), show: showConfirmPass, toggle: () => setShowConfirmPass(!showConfirmPass), error: isPasswordMismatch ? t('profile.password.notMatch') : '' },
  ] as const;

  return (
    <div>
      <h2 className="panel-title">{t('profile.password.title')}</h2>
      <p className="profile-hint">Mật khẩu mới nên có ít nhất 8 ký tự, gồm chữ hoa, chữ thường và số.</p>
      <form onSubmit={handlePasswordSubmit} className="profile-form" autoComplete="off">
        {fields.map(field => (
          <div key={field.key} className="input-group">
            <label className="input-label">{field.label}</label>
            <div className="password-field">
              <input type={field.show ? 'text' : 'password'} className="input-field" value={passwords[field.key]} onChange={e => setPasswords({ ...passwords, [field.key]: e.target.value })} autoComplete="new-password" required />
              <button type="button" onClick={field.toggle} aria-label={field.label}>
                {field.show ? <FaEyeSlash /> : <FaEye />}
              </button>
            </div>
            {field.error && <span className="field-error">{field.error}</span>}
          </div>
        ))}
        <button type="submit" className="btn btn-primary" disabled={changePasswordMutation.isPending || isFormInvalid}>
          {changePasswordMutation.isPending ? t('profile.password.updatingBtn') : t('profile.password.updateBtn')}
        </button>
      </form>
    </div>
  );
};

export default ChangePasswordTab;
