const app = getApp();
const api = require('../../utils/api.js');

Page({
  data: {
    activityId: null,
    activityTitle: '请先报名活动',
    activityDate: '',
    activityHours: '',
    text: '',
    photos: [],
    tags: ['#校园劳动'],
    activities: []
  },

  syncCurrent() {
    const a = this.data.activities.find(x => x.id === this.data.activityId);
    if (a) this.setData({ activityTitle: a.title, activityDate: a.date, activityHours: a.hours });
  },

  onLoad(opts) {
    if (opts.aid) this.data.activityId = parseInt(opts.aid);
    this.loadActivities();
    if (opts.aid) this.loadExistingSubmission(parseInt(opts.aid));
  },

  async loadActivities() {
    try {
      const list = await api.activityMyEnrolled();
      this.setData({ activities: list });
      if (!this.data.activityId && list.length > 0) {
        this.setData({ activityId: list[0].id });
      }
      this.syncCurrent();
    } catch (e) {}
  },

  async loadExistingSubmission(aid) {
    try {
      const s = await app.request({ url: '/submissions/mine?activityId=' + aid });
      if (s && s.content) {
        const imgs = s.images ? JSON.parse(s.images) : [];
        this.setData({ text: s.content, photos: imgs.map(u => ({ url: u })) });
      }
    } catch (e) {}
  },

  onPickActivity(e) {
    const i = parseInt(e.detail.value);
    const a = this.data.activities[i];
    if (!a) return;
    this.setData({ activityId: a.id });
    this.syncCurrent();
    this.loadExistingSubmission(a.id);
  },

  onTextInput(e) {
    this.setData({ text: e.detail.value });
  },

  onAddTag() {
    wx.showModal({
      title: '添加标签', editable: true, placeholderText: '如：#校园绿化',
      success: (r) => {
        if (r.confirm && r.content) {
          let t = r.content.trim();
          if (!t.startsWith('#')) t = '#' + t;
          this.setData({ tags: this.data.tags.concat([t]) });
        }
      }
    });
  },

  onRemoveTag(e) {
    const i = e.currentTarget.dataset.i;
    const tags = this.data.tags.slice();
    tags.splice(i, 1);
    this.setData({ tags });
  },

  onAddPhoto() {
    const remain = 9 - this.data.photos.length;
    if (remain <= 0) { wx.showToast({ title: '最多 9 张', icon: 'none' }); return; }
    wx.chooseMedia({
      count: remain, mediaType: ['image'], sourceType: ['album', 'camera'],
      success: async (res) => {
        for (const f of res.tempFiles) {
          await this.uploadOne(f.tempFilePath);
        }
      }
    });
  },

  uploadOne(localPath) {
    return new Promise((resolve) => {
      wx.uploadFile({
        url: app.globalData.baseUrl + '/submissions/upload',
        filePath: localPath,
        name: 'file',
        header: { 'Authorization': 'Bearer ' + (wx.getStorageSync('token') || '') },
        success: (res) => {
          try {
            const body = JSON.parse(res.data);
            if (body.code === 0) {
              this.setData({ photos: this.data.photos.concat([{ url: body.data.url, local: localPath }]) });
            } else {
              wx.showToast({ title: body.msg || '上传失败', icon: 'none' });
            }
          } catch (e) {}
          resolve();
        },
        fail: () => { wx.showToast({ title: '上传失败', icon: 'none' }); resolve(); }
      });
    });
  },

  onRemovePhoto(e) {
    const i = e.currentTarget.dataset.i;
    const photos = this.data.photos.slice();
    photos.splice(i, 1);
    this.setData({ photos });
  },

  onPreviewPhoto(e) {
    const i = e.currentTarget.dataset.i;
    const urls = this.data.photos.map(p => p.url);
    wx.previewImage({ current: urls[i], urls });
  },

  async onSubmit() {
    if (!this.data.activityId) { wx.showToast({ title: '请选择活动', icon: 'none' }); return; }
    if (!this.data.text.trim()) { wx.showToast({ title: '请填写反思内容', icon: 'none' }); return; }
    wx.showLoading({ title: '提交中...' });
    try {
      await app.request({
        url: '/submissions', method: 'POST',
        data: {
          activityId: this.data.activityId,
          content: this.data.text,
          images: this.data.photos.map(p => p.url)
        }
      });
      wx.hideLoading();
      wx.showToast({ title: '提交成功，等待评阅', icon: 'success' });
      setTimeout(() => wx.switchTab({ url: '/pages/my/my' }), 900);
    } catch (e) {
      wx.hideLoading();
    }
  }
});
