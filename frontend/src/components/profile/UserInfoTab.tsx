import React, { useState, useEffect } from 'react';
import { FaUser } from 'react-icons/fa';
import api from '../../api/axiosConfig';
import { UserService } from '../../services/UserService';
import { useAuthStore } from '../../store/useAuthStore';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useTranslation } from 'react-i18next';
import { isValidEmail } from '../../utils/validation';
import { findOversizedFiles, oversizedFilesMessage } from '../../utils/uploadLimits';

interface UserInfoTabProps {
  initialProfile: any;
  setMessage: (msg: { text: string; type: string }) => void;
}

const UserInfoTab: React.FC<UserInfoTabProps> = ({ initialProfile, setMessage }) => {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [profile, setProfile] = useState({ fullName: '', email: '', phone: '', avatar: '' });
  const [uploadingAvatar, setUploadingAvatar] = useState(false);
  const [currentPassword, setCurrentPassword] = useState('');

  useEffect(() => {
    if (initialProfile) {
      setProfile({
        fullName: initialProfile.fullName || '',
        email: initialProfile.email || '',
        phone: initialProfile.phone || '',
        avatar: initialProfile.avatar || ''
      });
    }
  }, [initialProfile]);

  const updateProfileMutation = useMutation({
    mutationFn: (data: any) => UserService.updateProfile(data),
    onSuccess: () => {
      setMessage({ text: t('profile.userInfo.successMsg'), type: 'success' });
      setCurrentPassword('');
      queryClient.invalidateQueries({ queryKey: ['profile'] });
    },
    onError: (error: any) => {
      setMessage({ text: error.response?.data?.message || t('profile.userInfo.errorMsg'), type: 'error' });
    }
  });

  const handleAvatarUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    if (!e.target.files || e.target.files.length === 0) return;
    const file = e.target.files[0];

    // Server chặn file quá khổ ngay từ bước đọc multipart; báo trước ở đây để
    // khách không phải chờ tải xong mới nhận lỗi.
    const oversized = findOversizedFiles([file]);
    if (oversized.length > 0) {
      setMessage({ text: oversizedFilesMessage(oversized), type: 'error' });
      e.target.value = '';
      return;
    }

    const formData = new FormData();
    formData.append('file', file);
    setUploadingAvatar(true);
    try {
      const res = await api.post('/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      const url = res.data?.data?.url || res.data?.url || res.data;
      if (typeof url === 'string') {
        await UserService.updateAvatar(url);
        setProfile({ ...profile, avatar: url });
        setMessage({ text: t('profile.userInfo.successMsg'), type: 'success' });
        const user = useAuthStore.getState().user;
        if (user) {
          useAuthStore.getState().updateUser({ avatar: url, avatarUrl: url });
        }
        queryClient.invalidateQueries({ queryKey: ['profile'] });
      }
    } catch (err: any) {
      const errorMessage = err.response?.data?.message || t('profile.userInfo.errorMsg');
      setMessage({ text: errorMessage, type: 'error' });
    } finally {
      setUploadingAvatar(false);
    }
  };

  const handleProfileSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    updateProfileMutation.mutate({ ...profile, currentPassword: isEmailChanged ? currentPassword : undefined });
  };

  const isEmailInvalid = profile.email.length > 0 && !isValidEmail(profile.email);
  const isPhoneInvalid = profile.phone.length > 0 && !/^(0|\+84)[0-9]{9}$/.test(profile.phone);
  const isFormInvalid = isEmailInvalid || isPhoneInvalid;
  // Email là nơi nhận mã khôi phục mật khẩu, nên backend đòi mật khẩu khi đổi.
  const isEmailChanged = !!initialProfile && profile.email.toLowerCase() !== (initialProfile.email || '').toLowerCase();

  return (
    <div>
      <h2 className="panel-title">{t('profile.userInfo.title')}</h2>
      <div className="profile-avatar">
        <span className="profile-avatar__image">
          {profile.avatar ? <img src={profile.avatar} alt="Avatar" /> : <FaUser />}
        </span>
        <div>
          <input type="file" id="avatar-upload" hidden accept="image/*" onChange={handleAvatarUpload} />
          <label htmlFor="avatar-upload" className="btn btn-secondary btn-sm">
            {uploadingAvatar ? 'Đang tải...' : 'Thay đổi ảnh'}
          </label>
          <p>Chấp nhận JPG, PNG hoặc GIF</p>
        </div>
      </div>
      <form onSubmit={handleProfileSubmit} className="profile-form" autoComplete="off">
        <div className="input-group">
          <label className="input-label">{t('profile.userInfo.fullName')}</label>
          <input type="text" className="input-field" value={profile.fullName} onChange={e => setProfile({...profile, fullName: e.target.value})} autoComplete="off" required />
        </div>
        <div className="input-group">
          <label className="input-label">{t('profile.userInfo.email')}</label>
          <input type="email" className="input-field" value={profile.email} onChange={e => setProfile({...profile, email: e.target.value})} autoComplete="off" required />
          {isEmailInvalid && <span className="field-error">Vui lòng nhập email hợp lệ (vd: abc@gmail.com).</span>}
        </div>
        {isEmailChanged && (
          <div className="input-group">
            <label className="input-label" htmlFor="profile-current-password">{t('profile.password.currentPass')}</label>
            <input id="profile-current-password" type="password" className="input-field" value={currentPassword} onChange={e => setCurrentPassword(e.target.value)} autoComplete="current-password" required />
            <span className="profile-field-note">{t('profile.userInfo.emailNeedsPassword')}</span>
          </div>
        )}
        <div className="input-group">
          <label className="input-label">{t('profile.userInfo.phone')}</label>
          <input type="text" className="input-field" value={profile.phone} onChange={e => setProfile({...profile, phone: e.target.value})} pattern="^(0|\+84)[0-9]{9}$" title="Vui lòng nhập đúng số điện thoại Việt Nam" autoComplete="off" required />
          {isPhoneInvalid && <span className="field-error">Vui lòng nhập đúng số điện thoại (vd: 0912345678).</span>}
        </div>
        <button type="submit" className="btn btn-primary" disabled={updateProfileMutation.isPending || isFormInvalid}>
          {updateProfileMutation.isPending ? t('profile.userInfo.savingBtn') : t('profile.userInfo.saveBtn')}
        </button>
      </form>
    </div>
  );
};

export default UserInfoTab;
