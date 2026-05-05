const api = require('../../utils/api.js');
const app = getApp();

// Haversine 距离（米）
function distance(lat1, lng1, lat2, lng2) {
  const R = 6371000;
  const toRad = d => d * Math.PI / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a = Math.sin(dLat / 2) ** 2 +
            Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(a));
}

Page({
  data: {
    mode: 'qr',
    activities: [],
    currentIdx: 0,
    current: null,        // 当前选中的活动（含 lat/lng/location/geoRadius）
    userLat: null,
    userLng: null,
    distanceM: null,
    inRange: false,
    mapCenter: { lat: 34.752, lng: 113.625 },
    markers: [],
    circles: []
  },

  onShow() { this.load(); },

  async load() {
    try {
      const list = await api.activityMyEnrolled();
      // 优先选择进行中/报名中的活动
      const sortable = list.slice().sort((a, b) => {
        const rank = s => s === '进行中' ? 0 : s === '报名中' ? 1 : 2;
        return rank(a.status) - rank(b.status);
      });
      this.setData({ activities: sortable });
      if (sortable.length > 0) this.pickActivity(0);
    } catch (e) {}
  },

  pickActivity(idx) {
    const a = this.data.activities[idx];
    if (!a) return;
    this.setData({ currentIdx: idx, current: a });
    this.refreshMap();
    this.locateMe();
  },

  onPickActivity(e) {
    this.pickActivity(parseInt(e.detail.value));
  },

  // 计算并重建地图标记/圆
  refreshMap() {
    const a = this.data.current;
    if (!a || !a.lat || !a.lng) return;
    const markers = [{
      id: 1,
      latitude: a.lat,
      longitude: a.lng,
      iconPath: '/assets/icons/pin-brand.png',
      width: 36,
      height: 36,
      anchor: { x: 0.5, y: 1 },
      callout: { content: a.location, color: '#1a2a1f', fontSize: 12, borderRadius: 8, padding: 6, display: 'ALWAYS', bgColor: '#ffffff' }
    }];
    const circles = [{
      latitude: a.lat,
      longitude: a.lng,
      radius: a.geoRadius || 100,
      fillColor: '#2d7a4f33',
      color: '#2d7a4f',
      strokeWidth: 2
    }];
    this.setData({
      mapCenter: { lat: a.lat, lng: a.lng },
      markers, circles
    });
  },

  locateMe() {
    wx.getLocation({
      type: 'gcj02',
      success: (res) => {
        const a = this.data.current;
        let d = null, inRange = false;
        if (a && a.lat && a.lng) {
          d = Math.round(distance(res.latitude, res.longitude, a.lat, a.lng));
          inRange = d <= (a.geoRadius || 100);
        }
        this.setData({
          userLat: res.latitude,
          userLng: res.longitude,
          distanceM: d,
          inRange
        });
      },
      fail: () => {
        this.setData({ distanceM: null, inRange: false });
      }
    });
  },

  onMode(e) { this.setData({ mode: e.currentTarget.dataset.m }); },

  onScan() {
    wx.scanCode({
      onlyFromCamera: false,
      success: (res) => this.doCheckin(res.result),
      fail: () => wx.showToast({ title: '扫码取消', icon: 'none' })
    });
  },

  onManualInput() {
    wx.showModal({
      title: '输入活动码（开发用）',
      editable: true,
      placeholderText: 'qr-act-1-xxxx',
      success: (r) => {
        if (r.confirm && r.content) this.doCheckin(r.content.trim());
      }
    });
  },

  async doCheckin(code) {
    wx.showLoading({ title: '定位中...', mask: true });
    let lat = this.data.userLat, lng = this.data.userLng;
    if (lat == null || lng == null) {
      try {
        const loc = await new Promise((resolve, reject) =>
          wx.getLocation({ type: 'gcj02', success: resolve, fail: reject }));
        lat = loc.latitude; lng = loc.longitude;
      } catch (e) {
        // B17 兜底：定位失败也允许继续签到（后端会跳过围栏校验）
        wx.hideLoading();
        const ok = await new Promise(res => wx.showModal({
          title: '位置权限未授予',
          content: '是否仍以"位置未知"方式继续签到？教师后续可在考勤名单中标记。',
          confirmText: '继续签到',
          success: r => res(r.confirm)
        }));
        if (!ok) return;
        lat = null; lng = null;
      }
    }
    wx.showLoading({ title: '签到中...', mask: true });
    try {
      const r = await app.request({
        url: '/checkin', method: 'POST',
        data: { code, lat, lng, deviceId: wx.getStorageSync('deviceId') || '' }
      });
      wx.hideLoading();
      wx.redirectTo({
        url: `/pages/checkin-success/checkin-success?aid=${r.activityId}&title=${encodeURIComponent(r.activityTitle)}&loc=${encodeURIComponent(r.location || '')}&dist=${r.distance == null ? '' : r.distance}&at=${encodeURIComponent(r.checkinAt)}&repeated=${r.repeated ? 1 : 0}`
      });
    } catch (e) {
      wx.hideLoading();
    }
  },

  onConfirm() { return this.onManualInput(); },

  onRefreshLocation() {
    wx.showToast({ title: '重新定位中', icon: 'loading' });
    this.locateMe();
  }
});
