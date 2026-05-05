const app = getApp();

Page({
  data: { keyword: '', list: [] },

  onShow() { this.load(); },

  async load() {
    try {
      const q = this.data.keyword ? '?keyword=' + encodeURIComponent(this.data.keyword) : '';
      const list = await app.request({ url: '/stats/students' + q });
      this.setData({ list });
    } catch (e) {}
  },

  onKeyword(e) { this.setData({ keyword: e.detail.value }); },
  onSearch()   { this.load(); }
});
