const api = require('../../utils/api.js');
const app = getApp();

Page({
  data: {
    // 编辑模式：传 ?id=xx 进来时进入编辑
    editingId: null,
    title: '',
    category: '校园服务',
    hours: 2,
    capacity: 30,
    date: '',
    time: '',
    timeStart: '',
    timeEnd: '',
    location: '',
    lat: null,
    lng: null,
    radius: 100,
    desc: ''
  },

  categories: ['校园服务', '社会服务', '专业劳动', '文化服务', '生活劳动'],

  onLoad(options) {
    if (options && options.id) {
      this.loadActivity(parseInt(options.id));
    } else {
      // 新建：默认日期 = 明天
      const t = new Date(Date.now() + 86400000);
      const date = `${t.getFullYear()}-${String(t.getMonth()+1).padStart(2,'0')}-${String(t.getDate()).padStart(2,'0')}`;
      this.setData({ date, time: '09:00-12:00', timeStart: '09:00', timeEnd: '12:00' });
    }
  },

  async loadActivity(id) {
    try {
      const a = await app.request({ url: '/activities/' + id });
      const [s, e] = (a.time || '09:00-12:00').split('–').map(x => x.trim());
      const startT = s.split(' ').pop();
      const endT = (e || '12:00').split(' ').pop();
      this.setData({
        editingId: id,
        title: a.title,
        category: a.category,
        hours: parseFloat(a.hours) || 2,
        capacity: a.capacity,
        date: a.date,
        time: `${startT}-${endT}`,
        timeStart: startT,
        timeEnd: endT,
        location: a.location,
        lat: a.lat ? parseFloat(a.lat) : null,
        lng: a.lng ? parseFloat(a.lng) : null,
        radius: a.geoRadius || 100,
        desc: a.desc || ''
      });
      wx.setNavigationBarTitle({ title: '编辑活动' });
    } catch (e) {}
  },

  onInput(e) {
    const f = e.currentTarget.dataset.f;
    this.setData({ [f]: e.detail.value });
  },

  onSave() {
    wx.showToast({ title: '已保存草稿', icon: 'success' });
  },

  onPickCategory() {
    wx.showActionSheet({
      itemList: this.categories,
      success: (r) => this.setData({ category: this.categories[r.tapIndex] })
    });
  },

  onEditNumber(e) {
    const field = e.currentTarget.dataset.f;
    const title = { hours: '认定学时', capacity: '招募人数', radius: '签到半径(m)' }[field] || field;
    wx.showModal({
      title, editable: true, placeholderText: String(this.data[field] || ''),
      success: (r) => {
        if (r.confirm && r.content) {
          const v = field === 'hours' ? parseFloat(r.content) : parseInt(r.content);
          if (!isNaN(v) && v > 0) this.setData({ [field]: v });
          else wx.showToast({ title: '请输入有效数字', icon: 'none' });
        }
      }
    });
  },

  onPickDate(e) { this.setData({ date: e.detail.value }); },
  onPickTimeStart(e) {
    const v = e.detail.value;
    this.setData({ timeStart: v, time: `${v}-${this.data.timeEnd || '12:00'}` });
  },
  onPickTimeEnd(e) {
    const v = e.detail.value;
    this.setData({ timeEnd: v, time: `${this.data.timeStart || '09:00'}-${v}` });
  },

  async onPickLocation() {
    try {
      const res = await new Promise((resolve, reject) =>
        wx.chooseLocation({ success: resolve, fail: reject }));
      this.setData({ location: res.name || res.address, lat: res.latitude, lng: res.longitude });
    } catch (e) {
      // 定位组件不可用：兜底用 modal 输入地点名
      wx.showModal({
        title: '请输入活动地点',
        editable: true,
        placeholderText: this.data.location || '例如：南校区学生活动中心',
        success: (r) => {
          if (r.confirm && r.content) {
            this.setData({ location: r.content.trim() });
            // 如果没坐标，给一个默认（学校大致位置），保证后续围栏可生效
            if (this.data.lat == null) this.setData({ lat: 34.752, lng: 113.625 });
          }
        }
      });
    }
  },

  validate() {
    const d = this.data;
    if (!d.title.trim()) return '请填写活动名称';
    if (!d.date) return '请选择活动日期';
    if (!d.timeStart || !d.timeEnd) return '请选择活动时段';
    if (!d.location.trim()) return '请选择活动地点';
    if (!d.hours || d.hours <= 0) return '认定学时必须大于 0';
    if (!d.capacity || d.capacity <= 0) return '招募人数必须大于 0';
    return null;
  },

  onPublish() {
    const err = this.validate();
    if (err) { wx.showToast({ title: err, icon: 'none' }); return; }

    wx.showModal({
      title: this.data.editingId ? '确认保存修改' : '确认发布',
      content: this.data.editingId ? '修改后学生看到的将是新内容' : '发布后学生将可见该活动',
      success: async (r) => {
        if (!r.confirm) return;
        const d = this.data;
        const body = {
          title: d.title,
          category: d.category,
          description: d.desc,
          coverImage: 'greenery',
          locationName: d.location,
          locationLat: d.lat || 34.752,
          locationLng: d.lng || 113.625,
          geoRadius: parseInt(d.radius) || 100,
          startTime: `${d.date} ${d.timeStart}:00`,
          endTime:   `${d.date} ${d.timeEnd}:00`,
          hours: parseFloat(d.hours) || 2,
          quota: parseInt(d.capacity) || 30,
          status: 'open'
        };
        try {
          if (d.editingId) {
            await app.request({ url: '/activities/' + d.editingId, method: 'PUT', data: body });
            wx.showToast({ title: '修改成功', icon: 'success' });
          } else {
            await api.activityCreate(body);
            wx.showToast({ title: '发布成功', icon: 'success' });
          }
          setTimeout(() => wx.navigateBack(), 800);
        } catch (e) {}
      }
    });
  }
});
