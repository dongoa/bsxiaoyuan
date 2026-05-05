const app = getApp();

Page({
  data: { info: { tables: {} } },

  onShow() { this.load(); },

  async load() {
    try {
      const info = await app.request({ url: '/admin/system-info' });
      this.setData({ info });
    } catch (e) {}
  },

  onRefresh() {
    wx.showLoading({ title: '刷新中...' });
    this.load().finally(() => {
      wx.hideLoading();
      wx.showToast({ title: '已更新', icon: 'success' });
    });
  },

  onClearLocalCache() {
    wx.showModal({
      title: '清理本地缓存？',
      content: '将清除本地存储的登录态、设备号、临时数据。清理后需重新登录。',
      success: (r) => {
        if (!r.confirm) return;
        wx.clearStorageSync();
        wx.showToast({ title: '缓存已清理', icon: 'success' });
        setTimeout(() => wx.reLaunch({ url: '/pages/landing/landing' }), 800);
      }
    });
  },

  onResetDemo() {
    wx.showModal({
      title: '重置演示数据？',
      content: '此操作会清空所有签到、成果、消息、报名记录，并恢复初始种子数据。此操作不可撤销。',
      confirmText: '确认重置',
      confirmColor: '#d9524a',
      success: async (r) => {
        if (!r.confirm) return;
        wx.showLoading({ title: '重置中...', mask: true });
        try {
          const res = await app.request({ url: '/admin/reset-demo', method: 'POST' });
          wx.hideLoading();
          wx.showModal({
            title: '重置完成',
            content: `${res.message}\n本次影响 ${res.affectedRows} 行。`,
            showCancel: false
          });
          this.load();
        } catch (e) {
          wx.hideLoading();
        }
      }
    });
  }
});
