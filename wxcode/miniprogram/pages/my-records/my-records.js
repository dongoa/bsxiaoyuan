const app = getApp();

Page({
  data: {
    filter: 'all',
    records: [],
    filtered: [],
    reviewedCount: 0,
    totalHours: '0.0'
  },

  onShow() { this.load(); },

  async load() {
    try {
      const records = await app.request({ url: '/stats/my-records' });
      const reviewedCount = records.filter(r => r.status === '已认定').length;
      const totalHours = records
        .filter(r => r.status === '已认定')
        .reduce((sum, r) => sum + Number(r.hours || 0), 0)
        .toFixed(1);
      this.setData({ records, reviewedCount, totalHours });
      this.applyFilter();
    } catch (e) {}
  },

  onFilter(e) {
    this.setData({ filter: e.currentTarget.dataset.f }, () => this.applyFilter());
  },

  applyFilter() {
    const f = this.data.filter;
    let list = this.data.records;
    if (f === 'reviewed') list = list.filter(r => r.status === '已认定');
    else if (f === 'pending') list = list.filter(r => r.status !== '已认定');
    this.setData({ filtered: list });
  },

  onTapRec(e) {
    const id = e.currentTarget.dataset.id;
    if (id) wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + id });
  }
});
