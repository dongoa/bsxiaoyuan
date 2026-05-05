const app = getApp();

Page({
  data: { list: [] },

  onShow() { this.load(); },

  async load() {
    try {
      const list = await app.request({ url: '/activities/my-teaching' });
      this.setData({ list });
    } catch (e) {}
  },

  onCreate() { wx.navigateTo({ url: '/pages/teacher-publish/teacher-publish' }); },
  onView(e)  { wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + e.currentTarget.dataset.id }); },
  onEdit(e)  { wx.navigateTo({ url: '/pages/teacher-publish/teacher-publish?id=' + e.currentTarget.dataset.id }); },

  onClose(e) {
    const id = e.currentTarget.dataset.id;
    wx.showModal({
      title: '结束活动',
      content: '结束后学生不能再签到/提交。确认结束吗？',
      confirmText: '结束', confirmColor: '#d68b3c',
      success: async (r) => {
        if (!r.confirm) return;
        try {
          await app.request({ url: '/activities/' + id + '/close', method: 'POST' });
          wx.showToast({ title: '已结束', icon: 'success' });
          this.load();
        } catch (e) {}
      }
    });
  },

  onDelete(e) {
    const { id, title } = e.currentTarget.dataset;
    wx.showModal({
      title: '删除活动',
      content: `确认删除"${title}"？相关报名/签到/成果都会一起删除，不可恢复。`,
      confirmText: '删除', confirmColor: '#d9524a',
      success: async (r) => {
        if (!r.confirm) return;
        try {
          await app.request({ url: '/activities/' + id, method: 'DELETE' });
          wx.showToast({ title: '已删除', icon: 'success' });
          this.load();
        } catch (e) {}
      }
    });
  }
});
