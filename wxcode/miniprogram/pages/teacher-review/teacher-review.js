const app = getApp();

Page({
  data: {
    pendingList: [],
    current: null,
    currentImages: [],
    dims: [
      { k: '态度认真', v: 5 },
      { k: '劳动成效', v: 4 },
      { k: '团队协作', v: 5 },
      { k: '报告质量', v: 4 },
      { k: '安全规范', v: 5 }
    ],
    total: 23,
    totalScore: 92,
    hours: 3,
    feedback: ''
  },

  onShow() { this.loadPending(); },

  parseImages(item) {
    if (!item || !item.images) return [];
    try {
      const arr = typeof item.images === 'string' ? JSON.parse(item.images) : item.images;
      return Array.isArray(arr) ? arr.filter(Boolean) : [];
    } catch (e) { return []; }
  },

  async loadPending() {
    try {
      const list = await app.request({ url: '/submissions/pending' });
      const cur = list[0] || null;
      this.setData({
        pendingList: list,
        current: cur,
        currentImages: this.parseImages(cur),
        hours: cur ? (cur.hours || 3) : 3
      });
    } catch (e) {}
  },

  onPickPending(e) {
    const idx = e.currentTarget.dataset.i;
    const cur = this.data.pendingList[idx];
    this.setData({
      current: cur,
      currentImages: this.parseImages(cur),
      hours: cur.hours || 3,
      feedback: ''
    });
  },

  onPreviewPhoto(e) {
    const i = e.currentTarget.dataset.i;
    const urls = this.data.currentImages;
    wx.previewImage({ current: urls[i], urls });
  },

  onFeedback(e) { this.setData({ feedback: e.detail.value }); },

  onSetScore(e) {
    const i = e.currentTarget.dataset.i;
    const v = e.currentTarget.dataset.v;
    const dims = this.data.dims;
    dims[i].v = v;
    const total = dims.reduce((s, d) => s + d.v, 0);
    // 5 分制 25 分 → 百分制：total × 4
    this.setData({ dims, total, totalScore: total * 4 });
  },

  async onApprove() {
    if (!this.data.current) { wx.showToast({ title: '没有待评阅', icon: 'none' }); return; }
    try {
      await app.request({
        url: '/submissions/' + this.data.current.id + '/review',
        method: 'POST',
        data: { score: this.data.totalScore, comment: this.data.feedback || '评阅通过' }
      });
      wx.showToast({ title: '已通过', icon: 'success' });
      setTimeout(() => this.loadPending(), 600);
    } catch (e) {}
  },

  async onReject() {
    if (!this.data.current) return;
    try {
      await app.request({
        url: '/submissions/' + this.data.current.id + '/review',
        method: 'POST',
        data: { score: 0, comment: this.data.feedback || '需补充材料' }
      });
      wx.showToast({ title: '已打回', icon: 'none' });
      setTimeout(() => this.loadPending(), 600);
    } catch (e) {}
  }
});
