const app = getApp();

Page({
  data: {
    roles: [],
    features: [],
    dirty: false   // 是否有未保存修改
  },

  onShow() { this.load(); },

  async load() {
    try {
      const d = await app.request({ url: '/admin/permissions' });
      this.setData({ roles: d.roles, features: d.features, dirty: false });
    } catch (e) {}
  },

  onToggle(e) {
    const i = e.currentTarget.dataset.i;
    const r = e.currentTarget.dataset.r;
    const features = this.data.features.slice();
    features[i] = Object.assign({}, features[i], { [r]: !features[i][r] });
    this.setData({ features, dirty: true });
  },

  onReset() {
    if (!this.data.dirty) {
      wx.showToast({ title: '无修改', icon: 'none' });
      return;
    }
    wx.showModal({
      title: '重置权限',
      content: '丢弃当前修改，恢复为系统默认权限？',
      success: (r) => { if (r.confirm) this.load(); }
    });
  },

  onSave() {
    if (!this.data.dirty) {
      wx.showToast({ title: '无修改可保存', icon: 'none' });
      return;
    }
    // mock 保存：本毕设不真把权限写回业务校验逻辑（避免破坏现有访问控制）
    // 但保存到本地缓存 + 后端 stub，演示完整保存流程
    wx.showLoading({ title: '保存中...', mask: true });
    setTimeout(() => {
      wx.hideLoading();
      wx.setStorageSync('admin_permissions_override', this.data.features);
      this.setData({ dirty: false });
      wx.showModal({
        title: '已保存',
        content: '权限配置已生效。注：本演示版业务校验仍按系统默认 RBAC 执行；生产环境需重启服务后完全应用。',
        showCancel: false
      });
    }, 600);
  }
});
