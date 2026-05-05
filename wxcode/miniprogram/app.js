// app.js
App({
  onLaunch() {
    wx.getSystemInfo({
      success: (res) => {
        this.globalData.systemInfo = res;
        this.globalData.statusBarHeight = res.statusBarHeight;
      }
    });

    // 恢复用户信息（若有）
    const user = wx.getStorageSync('user');
    if (user) {
      this.globalData.userInfo = user;
      this.globalData.role = user.role;
    }
  },

  globalData: {
    role: 'student',
    userInfo: null,
    systemInfo: null,
    statusBarHeight: 20,
    baseUrl: 'http://localhost:8088/api'
  },

  // 开发登录：切换角色演示
  devLogin(mockOpenid) {
    return new Promise((resolve, reject) => {
      wx.request({
        url: this.globalData.baseUrl + '/auth/dev-login',
        method: 'POST',
        data: { mockOpenid },
        header: { 'content-type': 'application/json' },
        success: (res) => {
          if (res.statusCode === 200 && res.data.code === 0) {
            const { token, user } = res.data.data;
            wx.setStorageSync('token', token);
            wx.setStorageSync('user', user);
            this.globalData.userInfo = user;
            this.globalData.role = user.role;
            resolve(user);
          } else {
            wx.showToast({ title: (res.data && res.data.msg) || '登录失败', icon: 'none' });
            reject(res.data);
          }
        },
        fail: (err) => {
          wx.showToast({ title: '无法连接后端 localhost:8088', icon: 'none' });
          reject(err);
        }
      });
    });
  },

  // 不带 token 的请求（登录/注册用）
  requestNoAuth(options) {
    return new Promise((resolve, reject) => {
      wx.request({
        url: this.globalData.baseUrl + options.url,
        method: options.method || 'POST',
        data: options.data || {},
        header: { 'content-type': 'application/json' },
        success: (res) => {
          if (res.statusCode === 200 && res.data.code === 0) {
            resolve(res.data.data);
          } else {
            wx.showToast({ title: (res.data && res.data.msg) || '请求失败', icon: 'none' });
            reject(res.data);
          }
        },
        fail: (err) => {
          wx.showToast({ title: '无法连接后端', icon: 'none' });
          reject(err);
        }
      });
    });
  },

  // 统一请求封装
  request(options) {
    return new Promise((resolve, reject) => {
      wx.request({
        url: this.globalData.baseUrl + options.url,
        method: options.method || 'GET',
        data: options.data || {},
        header: {
          'content-type': 'application/json',
          'Authorization': 'Bearer ' + (wx.getStorageSync('token') || '')
        },
        success: (res) => {
          if (res.statusCode === 200 && res.data.code === 0) {
            resolve(res.data.data);
          } else {
            wx.showToast({ title: res.data.msg || '请求失败', icon: 'none' });
            reject(res.data);
          }
        },
        fail: reject
      });
    });
  }
});
