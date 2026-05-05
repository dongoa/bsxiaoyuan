const app = getApp();

Page({
  data: {
    statusBarHeight: 20,
    capsuleSpacer: 40,
    mode: 'password',  // password / register / demo
    loading: '',
    username: '', password: '',
    regUsername: '', regPassword: '', regName: '', regClass: '',
    roles: [
      { key: 'student', openid: 'mock_student_001', title: '学生',
        name: '陈思远 · 202228034231', badge: '默认', tone: 'brand',
        icon: '/assets/icons/user-fill-white.svg',
        desc: '报名活动、扫码签到、上传成果、查看学时' },
      { key: 'teacher', openid: 'mock_teacher_001', title: '教师',
        name: '路成钢 · 指导教师', badge: '评阅', tone: 'accent',
        icon: '/assets/icons/doc-white.svg',
        desc: '发布活动、考勤管理、成果评阅、数据看板' },
      { key: 'admin', openid: 'mock_admin_001', title: '系统管理员',
        name: 'admin · 全局权限', badge: '管理', tone: 'dark',
        icon: '/assets/icons/filter-white.svg',
        desc: '用户管理、批量导入、全局数据、系统配置' }
    ]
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

  onMode(e) { this.setData({ mode: e.currentTarget.dataset.m }); },
  onInput(e) {
    const f = e.currentTarget.dataset.f;
    this.setData({ [f]: e.detail.value });
  },

  doLogin(authResult) {
    const { token, user } = authResult;
    wx.setStorageSync('token', token);
    wx.setStorageSync('user', user);
    app.globalData.userInfo = user;
    app.globalData.role = user.role;
    wx.showToast({ title: '欢迎 ' + user.name, icon: 'success', duration: 800 });
    setTimeout(() => {
      if (user.role === 'student') wx.switchTab({ url: '/pages/home/home' });
      else if (user.role === 'admin') wx.redirectTo({ url: '/pages/admin-dashboard/admin-dashboard' });
      else wx.redirectTo({ url: '/pages/teacher-dashboard/teacher-dashboard' });
    }, 600);
  },

  async onPasswordLogin() {
    if (this.data.loading) return;
    if (!this.data.username || !this.data.password) {
      wx.showToast({ title: '请填写账号和密码', icon: 'none' });
      return;
    }
    this.setData({ loading: 'pw' });
    try {
      const r = await app.requestNoAuth({
        url: '/auth/login-password',
        method: 'POST',
        data: { username: this.data.username, password: this.data.password }
      });
      this.doLogin(r);
    } catch (e) {
      this.setData({ loading: '' });
    }
  },

  async onRegister() {
    if (this.data.loading) return;
    if (!this.data.regUsername || !this.data.regPassword || !this.data.regName) {
      wx.showToast({ title: '请填写必填项', icon: 'none' });
      return;
    }
    this.setData({ loading: 'reg' });
    try {
      const r = await app.requestNoAuth({
        url: '/auth/register',
        method: 'POST',
        data: {
          username: this.data.regUsername,
          password: this.data.regPassword,
          name: this.data.regName,
          studentNo: this.data.regUsername,
          className: this.data.regClass
        }
      });
      this.doLogin(r);
    } catch (e) {
      this.setData({ loading: '' });
    }
  },

  async onPick(e) {
    const { key, openid } = e.currentTarget.dataset;
    if (this.data.loading) return;
    this.setData({ loading: key });
    try {
      const user = await app.devLogin(openid);
      // app.devLogin 已经存了 token，直接跳转
      wx.showToast({ title: '欢迎 ' + user.name, icon: 'success', duration: 800 });
      setTimeout(() => {
        if (user.role === 'student') wx.switchTab({ url: '/pages/home/home' });
        else if (user.role === 'admin') wx.redirectTo({ url: '/pages/admin-dashboard/admin-dashboard' });
        else wx.redirectTo({ url: '/pages/teacher-dashboard/teacher-dashboard' });
      }, 600);
    } catch (e) {
      this.setData({ loading: '' });
    }
  }
});
