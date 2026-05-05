const app = getApp();

Page({
  data: {
    statusBarHeight: 20,
    capsuleSpacer: 40,
    teacher: { name: '…', no: '', title: '' },
    stats: { activities: 0, ongoing: 0, pendingReviews: 0, totalCheckins: 0 },
    pending: [],
    weekly: [],
    maxV: 32
  },

  onLoad() {
    let spacer = 40;
    try {
      const cap = wx.getMenuButtonBoundingClientRect();
      const sys = getApp().globalData.systemInfo || wx.getSystemInfoSync();
      spacer = Math.max(0, (cap.bottom - sys.statusBarHeight) * 2);
    } catch (e) {}
    this.setData({
      statusBarHeight: getApp().globalData.statusBarHeight || 20,
      capsuleSpacer: spacer
    });
  },
  onShow() { this.load(); },

  async load() {
    try {
      const [me, stats, pending] = await Promise.all([
        app.request({ url: '/auth/me' }),
        app.request({ url: '/stats/teacher-dashboard' }),
        app.request({ url: '/submissions/pending?limit=5' })
      ]);
      const maxV = stats.weekly.reduce((m, d) => Math.max(m, d.v), 1);
      this.setData({
        teacher: { name: me.name, no: me.id + '', title: me.role === 'admin' ? '管理员' : '指导教师' },
        stats,
        pending,
        weekly: stats.weekly,
        maxV
      });
    } catch (e) { console.error(e); }
  },

  goPublish() { wx.navigateTo({ url: '/pages/teacher-publish/teacher-publish' }); },
  goReview() { wx.navigateTo({ url: '/pages/teacher-review/teacher-review' }); },
  goData() { wx.navigateTo({ url: '/pages/teacher-data/teacher-data' }); },
  goAttendance() { wx.navigateTo({ url: '/pages/teacher-attendance/teacher-attendance' }); },
  goActivities() { wx.navigateTo({ url: '/pages/teacher-activities/teacher-activities' }); },
  goStudents() { wx.navigateTo({ url: '/pages/teacher-students/teacher-students' }); },
  goAdminUsers() { wx.navigateTo({ url: '/pages/admin-users/admin-users' }); },
  goStudent() {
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
          if (u.role === 'student') {
            setTimeout(() => wx.switchTab({ url: '/pages/home/home' }), 500);
          } else if (u.role === 'admin') {
            setTimeout(() => wx.redirectTo({ url: '/pages/admin-dashboard/admin-dashboard' }), 500);
          } else {
            setTimeout(() => this.load(), 500);
          }
        } catch (e) {}
      }
    });
  }
});
