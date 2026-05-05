Page({
  data: {
    time: '', code: '', title: '', location: '', distance: '', repeated: false,
    statusBarHeight: 20
  },
  onLoad(options) {
    const now = new Date();
    const t = options.at
      ? decodeURIComponent(options.at).replace('T', ' ').slice(0, 19)
      : `${now.getFullYear()}-${String(now.getMonth()+1).padStart(2,'0')}-${String(now.getDate()).padStart(2,'0')}  ${String(now.getHours()).padStart(2,'0')}:${String(now.getMinutes()).padStart(2,'0')}:${String(now.getSeconds()).padStart(2,'0')}`;
    this.setData({
      time: t,
      code: 'CI-' + (options.aid || '0') + '-' + Date.now().toString().slice(-6),
      title: decodeURIComponent(options.title || '活动'),
      location: decodeURIComponent(options.loc || ''),
      distance: options.dist || '',
      repeated: options.repeated === '1',
      statusBarHeight: getApp().globalData.statusBarHeight || 20
    });
  },
  onUpload() { wx.navigateTo({ url: `/pages/upload/upload?aid=${this.data.code.split('-')[1]}` }); },
  onHome() { wx.switchTab({ url: '/pages/home/home' }); },
  onClose() { wx.navigateBack(); }
});
