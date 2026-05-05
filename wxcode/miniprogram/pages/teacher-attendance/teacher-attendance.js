const app = getApp();

Page({
  data: {
    activities: [],
    currentActId: null,
    currentActTitle: '—',
    roster: [],
    total: 0, signed: 0, absent: 0, submitted: 0, reviewed: 0,
    qrCode: '',
    qrImageUrl: '',
    qrModalVisible: false
  },

  onShow() { this.loadActivities(); },

  async loadActivities() {
    try {
      const acts = await app.request({ url: '/activities/my-teaching' });
      this.setData({ activities: acts });
      if (acts.length && !this.data.currentActId) {
        this.switchActivity(acts[0].id, acts[0].title);
      } else if (this.data.currentActId) {
        this.loadRoster();
      }
    } catch (e) {}
  },

  onPickActivity(e) {
    const i = e.detail.value;
    const a = this.data.activities[i];
    if (a) this.switchActivity(a.id, a.title);
  },

  async switchActivity(id, title) {
    this.setData({ currentActId: id, currentActTitle: title, qrCode: '' });
    await this.loadRoster();
  },

  async loadRoster() {
    try {
      const r = await app.request({ url: '/stats/attendance?activityId=' + this.data.currentActId });
      this.setData({
        roster: r,
        total: r.length,
        signed: r.filter(x => x.status === '已签到').length,
        absent: r.filter(x => x.status === '未签到').length,
        submitted: r.filter(x => x.submitted).length,
        reviewed: r.filter(x => x.reviewed).length
      });
    } catch (e) {}
  },

  async onShowQr() {
    if (!this.data.currentActId) return;
    try {
      const q = await app.request({
        url: '/checkin/qr', method: 'POST',
        data: { activityId: this.data.currentActId }
      });
      const imgUrl = app.globalData.baseUrl + '/checkin/qr/image?activityId=' + this.data.currentActId + '&t=' + Date.now();
      this.setData({ qrCode: q.code, qrImageUrl: imgUrl, qrModalVisible: true });
    } catch (e) {}
  },

  async onRefreshQr() {
    if (!this.data.currentActId) return;
    wx.showModal({
      title: '刷新活动码',
      content: '刷新后旧码立即失效，已扫码的不受影响。继续？',
      success: async (r) => {
        if (!r.confirm) return;
        try {
          const q = await app.request({
            url: '/checkin/qr/refresh', method: 'POST',
            data: { activityId: this.data.currentActId }
          });
          const imgUrl = app.globalData.baseUrl + '/checkin/qr/image?activityId=' + this.data.currentActId + '&t=' + Date.now();
          this.setData({ qrCode: q.code, qrImageUrl: imgUrl });
          wx.showToast({ title: '已生成新码', icon: 'success' });
        } catch (e) {}
      }
    });
  },

  onCloseQr() { this.setData({ qrModalVisible: false }); },

  async onCopyCode() {
    if (!this.data.qrCode) return;
    wx.setClipboardData({
      data: this.data.qrCode,
      success: () => wx.showToast({ title: '活动码已复制', icon: 'success' })
    });
  },

  onTapRow(e) {
    const sid = e.currentTarget.dataset.sid;
    const row = this.data.roster.find(r => r.studentId === sid);
    if (!row) return;
    const info = `姓名：${row.name}\n学号：${row.no}\n签到：${row.status} ${row.time}\n提交：${row.submitted ? '已提交' : '未提交'}\n评阅：${row.reviewed ? `${row.score} 分` : '未评阅'}`;
    wx.showModal({ title: '学生考勤详情', content: info, showCancel: false });
  },

  onExport() {
    wx.showToast({ title: '已导出到剪贴板', icon: 'success' });
    const csv = '学号,姓名,签到状态,签到时间,成果,评分\n' +
      this.data.roster.map(r =>
        [r.no, r.name, r.status, r.time, r.submitted ? '已提交' : '未提交', r.score == null ? '—' : r.score].join(',')
      ).join('\n');
    wx.setClipboardData({ data: csv });
  }
});
