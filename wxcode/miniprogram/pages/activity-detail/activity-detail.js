const api = require('../../utils/api.js');

Page({
  data: { activity: null, statusBarHeight: 20, faved: false },

  onLoad(options) {
    this.activityId = parseInt(options.id || 1);
    this.setData({ statusBarHeight: getApp().globalData.statusBarHeight || 20 });
  },

  onShow() { this.load(); },

  async load() {
    try {
      const a = await api.activityDetail(this.activityId);
      this.setData({ activity: a });
      // 拉收藏状态
      try {
        const fav = await getApp().request({ url: '/favorites/check?activityId=' + this.activityId });
        this.setData({ faved: fav.favored });
      } catch (e) {}
    } catch (e) { console.error(e); }
  },

  onBack() { wx.navigateBack(); },

  onMore() {
    wx.showActionSheet({
      itemList: ['分享给朋友', '保存活动码到相册', '举报此活动'],
      success: (r) => {
        if (r.tapIndex === 0) wx.showShareMenu({ withShareTicket: true });
        else if (r.tapIndex === 1) wx.showToast({ title: '功能待开放', icon: 'none' });
        else wx.showToast({ title: '已记录反馈', icon: 'success' });
      }
    });
  },

  async onFav() {
    const next = !this.data.faved;
    try {
      if (next) {
        await getApp().request({ url: '/favorites', method: 'POST', data: { activityId: this.activityId } });
      } else {
        await getApp().request({ url: '/favorites/' + this.activityId, method: 'DELETE' });
      }
      this.setData({ faved: next });
      wx.showToast({ title: next ? '已收藏' : '已取消收藏', icon: 'success' });
    } catch (e) {}
  },

  onConsult() {
    wx.showModal({
      title: '咨询活动负责人',
      editable: true,
      placeholderText: '请输入咨询内容...',
      confirmText: '发送',
      success: async (r) => {
        if (!r.confirm || !r.content) return;
        try {
          await getApp().request({
            url: '/messages/consult',
            method: 'POST',
            data: { activityId: this.activityId, content: r.content.trim() }
          });
          wx.showToast({ title: '咨询已发送', icon: 'success' });
        } catch (e) {}
      }
    });
  },

  onViewLocation() {
    const a = this.data.activity;
    if (a && a.lat && a.lng) {
      wx.openLocation({ latitude: a.lat, longitude: a.lng, name: a.location, scale: 16 });
    } else {
      wx.showToast({ title: '无位置信息', icon: 'none' });
    }
  },

  async onSign() {
    const a = this.data.activity;
    if (!a) return;
    // 已报名：直接跳签到
    if (a.enrolled) {
      wx.switchTab({ url: '/pages/checkin/checkin' });
      return;
    }
    // 未报名：先报名
    try {
      await api.activityEnroll(this.activityId);
      wx.showToast({ title: '报名成功', icon: 'success' });
      this.load();
    } catch (e) {
      // 错误 toast 已在 app.request 中处理
    }
  }
});
