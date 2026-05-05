const api = require('../../utils/api.js');

Page({
  data: {
    filters: ['全部', '校园服务', '社会服务', '专业劳动', '文化服务', '生活劳动'],
    currentFilter: '全部',
    featured: null,
    list: []
  },

  onShow() {
    this.load();
  },

  async load() {
    try {
      const list = await api.activityList({ category: this.data.currentFilter });
      this.setData({ list, featured: list[0] || null });
    } catch (e) { console.error(e); }
  },

  onFilter(e) {
    this.setData({ currentFilter: e.currentTarget.dataset.f }, () => this.load());
  },

  onDetail(e) {
    wx.navigateTo({ url: `/pages/activity-detail/activity-detail?id=${e.currentTarget.dataset.id}` });
  }
});
