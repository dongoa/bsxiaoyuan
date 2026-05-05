const app = getApp();

Page({
  data: {
    ranges: ['本周', '本月', '本学期', '全年'],
    current: '本学期',
    ring: [],          // 真实分类分布
    colleges: [],
    totalActivities: 0,
    totalCheckins: 0,
    totalHours: 0
  },

  onShow() { this.load(); },

  async load() {
    try {
      const [ring, colleges, dash] = await Promise.all([
        app.request({ url: '/stats/category-distribution' }),
        app.request({ url: '/stats/college-rank' }),
        app.request({ url: '/stats/teacher-dashboard' })
      ]);
      this.setData({
        ring: ring,
        colleges,
        totalActivities: dash.activities,
        totalCheckins: dash.totalCheckins,
        totalHours: dash.totalHours || 0
      });
    } catch (e) {}
  },

  onRange(e) { this.setData({ current: e.currentTarget.dataset.r }); }
});
