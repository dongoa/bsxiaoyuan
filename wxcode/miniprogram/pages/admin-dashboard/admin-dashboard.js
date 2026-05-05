const app = getApp();

Page({
  data: {
    statusBarHeight: 20,
    capsuleSpacer: 40,
    user: { name: '…' },
    overview: {}
  },

  onLoad() {
    let spacer = 40;
    try {
      const cap = wx.getMenuButtonBoundingClientRect();
      const sys = app.globalData.systemInfo || wx.getSystemInfoSync();
      spacer = Math.max(0, (cap.bottom - sys.statusBarHeight) * 2);
    } catch (e) {}
    this.setData({
      statusBarHeight: app.globalData.statusBarHeight || 20,
      capsuleSpacer: spacer
    });
  },

  onShow() { this.load(); },

  async load() {
    try {
      const [user, overview] = await Promise.all([
        app.request({ url: '/auth/me' }),
        app.request({ url: '/admin/overview' })
      ]);
      this.setData({ user, overview });
    } catch (e) {}
  },

  goUsers()       { wx.navigateTo({ url: '/pages/admin-users/admin-users' }); },
  goPermissions() { wx.navigateTo({ url: '/pages/admin-permissions/admin-permissions' }); },
  goMaintenance() { wx.navigateTo({ url: '/pages/admin-maintenance/admin-maintenance' }); },
  goStats()       { wx.navigateTo({ url: '/pages/teacher-data/teacher-data' }); },

  onSwitchRole() {
    wx.showActionSheet({
      itemList: ['学生（陈思远）', '教师（路成钢）', '管理员（admin）', '退出登录'],
      success: async (r) => {
        if (r.tapIndex === 3) {
          wx.showModal({
            title: '确认退出登录？',
            success: (rr) => {
              if (!rr.confirm) return;
              wx.removeStorageSync('token');
              wx.removeStorageSync('user');
              app.globalData.userInfo = null;
              wx.reLaunch({ url: '/pages/landing/landing' });
            }
          });
          return;
        }
        const accounts = ['mock_student_001', 'mock_teacher_001', 'mock_admin_001'];
        try {
          const u = await app.devLogin(accounts[r.tapIndex]);
          wx.showToast({ title: '已切换到 ' + u.name, icon: 'success' });
          setTimeout(() => {
            if (u.role === 'student') wx.switchTab({ url: '/pages/home/home' });
            else if (u.role === 'teacher') wx.redirectTo({ url: '/pages/teacher-dashboard/teacher-dashboard' });
            else this.load();
          }, 500);
        } catch (e) {}
      }
    });
  }
});
