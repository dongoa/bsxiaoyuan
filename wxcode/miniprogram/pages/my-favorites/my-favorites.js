const app = getApp();

Page({
  data: { list: [] },

  onShow() { this.load(); },

  async load() {
    try {
      const list = await app.request({ url: '/favorites/my' });
      this.setData({ list });
    } catch (e) {}
  },

  onView(e) {
    wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + e.currentTarget.dataset.id });
  },

  async onUnfav(e) {
    const id = e.currentTarget.dataset.id;
    try {
      await app.request({ url: '/favorites/' + id, method: 'DELETE' });
      wx.showToast({ title: '已取消收藏', icon: 'success' });
      this.load();
    } catch (e) {}
  }
});
