const app = getApp();

Page({
  data: {
    roles: ['全部', 'student', 'teacher', 'admin'],
    role: '全部',
    keyword: '',
    users: [],
    overview: {}
  },

  onShow() { this.load(); },

  async load() {
    try {
      const params = [];
      if (this.data.role !== '全部') params.push('role=' + this.data.role);
      if (this.data.keyword) params.push('keyword=' + encodeURIComponent(this.data.keyword));
      const [users, overview] = await Promise.all([
        app.request({ url: '/admin/users' + (params.length ? '?' + params.join('&') : '') }),
        app.request({ url: '/admin/overview' })
      ]);
      this.setData({ users, overview });
    } catch (e) {}
  },

  onPickRole(e) {
    this.setData({ role: this.data.roles[e.detail.value] }, () => this.load());
  },

  onKeyword(e) { this.setData({ keyword: e.detail.value }); },
  onSearch() { this.load(); },

  onCreate() {
    wx.showModal({
      title: '新建用户',
      placeholderText: '学号,姓名,班级',
      editable: true,
      success: async (r) => {
        if (!r.confirm || !r.content) return;
        const parts = r.content.split(',');
        try {
          await app.request({
            url: '/admin/users', method: 'POST',
            data: { role: 'student', studentNo: parts[0]||'', name: parts[1]||'', className: parts[2]||'', college: '智能感知与仪器学院' }
          });
          wx.showToast({ title: '已创建', icon: 'success' });
          this.load();
        } catch (e) {}
      }
    });
  },

  onBatchImport() {
    wx.showModal({
      title: '批量导入',
      placeholderText: '每行一条 学号,姓名,班级',
      editable: true,
      success: async (r) => {
        if (!r.confirm || !r.content) return;
        try {
          const res = await app.request({
            url: '/admin/users/batch-import', method: 'POST',
            data: { csv: r.content }
          });
          wx.showModal({
            title: '导入完成',
            content: `成功：${res.imported}，跳过：${res.skipped}`,
            showCancel: false
          });
          this.load();
        } catch (e) {}
      }
    });
  },

  onDelete(e) {
    const id = e.currentTarget.dataset.id;
    const name = e.currentTarget.dataset.name;
    wx.showModal({
      title: '删除用户',
      content: `确认删除 ${name} ？`,
      success: async (r) => {
        if (!r.confirm) return;
        try {
          await app.request({ url: '/admin/users/' + id, method: 'DELETE' });
          wx.showToast({ title: '已删除', icon: 'success' });
          this.load();
        } catch (e) {}
      }
    });
  }
});
