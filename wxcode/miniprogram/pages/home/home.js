const app = getApp();
const api = require('../../utils/api.js');

Page({
  data: {
    statusBarHeight: 20,
    capsuleSpacer: 40,
    today: '',
    user: { name: '…', totalHours: 0, requiredHours: 32 },
    percent: 0,
    nearby: null,
    recommended: []
  },

  onLoad() {
    // 计算胶囊避让高度：胶囊底边距状态栏 ≈ capsule.top + capsule.height + margin
    // 简单估算：iPhone 下 ~88rpx；安卓 ~72rpx，统一取 96rpx 留余量
    let spacer = 40;
    try {
      const cap = wx.getMenuButtonBoundingClientRect();
      const sysInfo = app.globalData.systemInfo || wx.getSystemInfoSync();
      spacer = Math.max(0, (cap.bottom - sysInfo.statusBarHeight) * 2); // px → rpx 简算
    } catch (e) {}

    const now = new Date();
    const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'];
    const today = `${weekdays[now.getDay()]} · ${now.getMonth() + 1}月${now.getDate()}日`;

    this.setData({
      statusBarHeight: app.globalData.statusBarHeight || 20,
      capsuleSpacer: spacer,
      today
    });
  },

  onShow() {
    this.loadAll();
  },

  async loadAll() {
    try {
      const me = await api.me();
      const recommended = await api.activityRecommended();
      const nearby = recommended[0] || null;
      const percent = me.requiredHours > 0
        ? Math.min(100, Math.round(me.totalHours / me.requiredHours * 100))
        : 0;
      this.setData({
        user: me,
        percent,
        nearby,
        recommended: recommended.slice(1, 3)
      });
    } catch (e) {
      console.error('[home] load failed', e);
    }
  },

  onActivityTap(e) {
    wx.navigateTo({ url: `/pages/activity-detail/activity-detail?id=${e.currentTarget.dataset.id}` });
  },

  onCheckinTap() { wx.switchTab({ url: '/pages/checkin/checkin' }); },
  onNotificationTap() { wx.switchTab({ url: '/pages/messages/messages' }); },
  onMoreActivities() { wx.switchTab({ url: '/pages/activities/activities' }); },
  onViewMap() {
    if (!this.data.nearby) return;
    const a = this.data.nearby;
    if (a.lat && a.lng) {
      wx.openLocation({ latitude: a.lat, longitude: a.lng, name: a.location, scale: 16 });
    } else {
      wx.showToast({ title: '无位置信息', icon: 'none' });
    }
  },

  onQuickAction(e) {
    const type = e.currentTarget.dataset.type;
    if (type === 'checkin') wx.switchTab({ url: '/pages/checkin/checkin' });
    else if (type === 'upload') wx.navigateTo({ url: '/pages/upload/upload' });
    else if (type === 'record') wx.switchTab({ url: '/pages/my/my' });
    else if (type === 'message') wx.switchTab({ url: '/pages/messages/messages' });
  }
});
