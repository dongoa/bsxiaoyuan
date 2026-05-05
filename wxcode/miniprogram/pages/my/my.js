const api = require('../../utils/api.js');
const app = getApp();

const ROLE_LABEL = { student: '学生', teacher: '教师', admin: '系统管理员' };

Page({
  data: {
    statusBarHeight: 20,
    capsuleSpacer: 40,
    role: 'student',
    roleLabel: '学生',
    user: { name: '…' },
    // 学生字段
    percent: 0,
    records: [],
    categories: [],
    // 教师字段
    teacherStats: { activities: 0, ongoing: 0, pendingReviews: 0, totalCheckins: 0 },
    // 管理员字段
    adminOverview: {}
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
      const u = await api.me();
      const role = u.role;
      const roleLabel = ROLE_LABEL[role] || role;

      // 公共字段
      const base = { user: u, role, roleLabel };

      if (role === 'student') {
        const [records, categories] = await Promise.all([
          app.request({ url: '/stats/my-records' }),
          app.request({ url: '/stats/my-categories' })
        ]);
        const percent = u.requiredHours > 0
          ? Math.min(100, Math.round(u.totalHours / u.requiredHours * 100)) : 0;
        this.setData({ ...base, percent, records, categories });
      } else if (role === 'teacher') {
        const teacherStats = await app.request({ url: '/stats/teacher-dashboard' });
        this.setData({ ...base, teacherStats });
      } else if (role === 'admin') {
        const adminOverview = await app.request({ url: '/admin/overview' });
        this.setData({ ...base, adminOverview });
      }
    } catch (e) { console.error(e); }
  },

  // 学生
  onViewAllRecords() { wx.navigateTo({ url: '/pages/my-records/my-records' }); },
  goFavorites()      { wx.navigateTo({ url: '/pages/my-favorites/my-favorites' }); },
  onTapRecord(e) {
    const id = e.currentTarget.dataset.id;
    if (id) wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + id });
  },

  // 教师入口
  goTeacherDashboard() { wx.redirectTo({ url: '/pages/teacher-dashboard/teacher-dashboard' }); },
  goPublish()          { wx.navigateTo({ url: '/pages/teacher-publish/teacher-publish' }); },
  goReview()           { wx.navigateTo({ url: '/pages/teacher-review/teacher-review' }); },
  goAttendance()       { wx.navigateTo({ url: '/pages/teacher-attendance/teacher-attendance' }); },
  goTeacherActivities(){ wx.navigateTo({ url: '/pages/teacher-activities/teacher-activities' }); },
  goTeacherStudents()  { wx.navigateTo({ url: '/pages/teacher-students/teacher-students' }); },

  // 管理员入口
  goAdminDashboard()   { wx.redirectTo({ url: '/pages/admin-dashboard/admin-dashboard' }); },
  goUsers()            { wx.navigateTo({ url: '/pages/admin-users/admin-users' }); },
  goPermissions()      { wx.navigateTo({ url: '/pages/admin-permissions/admin-permissions' }); },
  goMaintenance()      { wx.navigateTo({ url: '/pages/admin-maintenance/admin-maintenance' }); },

  onSwitchRole() {
    wx.showActionSheet({
      itemList: ['学生（陈思远）', '教师（路成钢）', '管理员（admin）', '退出登录'],
      success: async (r) => {
        if (r.tapIndex === 3) return this.onLogout();
        const accounts = ['mock_student_001', 'mock_teacher_001', 'mock_admin_001'];
        try {
          const u = await app.devLogin(accounts[r.tapIndex]);
          wx.showToast({ title: '已切换到 ' + u.name, icon: 'success' });
          setTimeout(() => {
            if (u.role === 'teacher') wx.redirectTo({ url: '/pages/teacher-dashboard/teacher-dashboard' });
            else if (u.role === 'admin') wx.redirectTo({ url: '/pages/admin-dashboard/admin-dashboard' });
            else this.load();
          }, 500);
        } catch (e) {}
      }
    });
  },

  onLogout() {
    wx.showModal({
      title: '确认退出登录？',
      content: '将清空本地登录信息，回到角色选择页',
      success: (r) => {
        if (!r.confirm) return;
        wx.removeStorageSync('token');
        wx.removeStorageSync('user');
        getApp().globalData.userInfo = null;
        wx.reLaunch({ url: '/pages/landing/landing' });
      }
    });
  }
});
