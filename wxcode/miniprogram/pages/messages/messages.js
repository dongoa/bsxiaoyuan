const app = getApp();

// 消息类型 → 图标 & 底色 tone
const TYPE_META = {
  '活动': { icon: '/assets/icons/bell-brand.svg',        tone: 'brand'  },
  '评阅': { icon: '/assets/icons/star-accent.svg',       tone: 'accent' },
  '通知': { icon: '/assets/icons/message-fill-ink-2.svg', tone: 'blue'  },
  '咨询': { icon: '/assets/icons/message-fill-accent.svg', tone: 'accent' },
  '互动': { icon: '/assets/icons/users-brand.svg',       tone: 'brand'  },
  '系统': { icon: '/assets/icons/message-ink-2.svg',     tone: 'neutral' }
};

Page({
  data: {
    filters: ['全部', '活动', '评阅', '通知', '互动'],
    current: '全部',
    categories: [
      { label: '活动提醒', icon: '/assets/icons/bell-brand.svg', count: 0, tone: 'brand' },
      { label: '考勤记录', icon: '/assets/icons/check-accent.svg', count: 0, tone: 'accent' },
      { label: '评阅反馈', icon: '/assets/icons/doc-brand.svg', count: 0, tone: 'blue' },
      { label: '系统通知', icon: '/assets/icons/message-ink-2.svg', count: 0, tone: 'neutral' }
    ],
    list: [],
    allList: []
  },

  onShow() { this.load(); },

  async load() {
    try {
      const all = await app.request({ url: '/messages' });
      const enriched = all.map(m => {
        const meta = TYPE_META[m.type] || TYPE_META['系统'];
        return Object.assign({}, m, { icon: meta.icon, tone: meta.tone });
      });
      this.setData({
        allList: enriched,
        list: this.filterBy(enriched, this.data.current),
        categories: [
          { label: '活动提醒', icon: '/assets/icons/bell-brand.svg',    count: enriched.filter(x => x.type === '活动' && x.unread).length, tone: 'brand' },
          { label: '考勤记录', icon: '/assets/icons/check-accent.svg',  count: 0, tone: 'accent' },
          { label: '评阅反馈', icon: '/assets/icons/doc-brand.svg',     count: enriched.filter(x => x.type === '评阅' && x.unread).length, tone: 'blue' },
          { label: '系统通知', icon: '/assets/icons/message-ink-2.svg', count: enriched.filter(x => x.type === '通知' && x.unread).length, tone: 'neutral' }
        ]
      });
    } catch (e) {}
  },

  filterBy(all, f) { return f === '全部' ? all : all.filter(x => x.type === f); },

  onFilter(e) {
    const f = e.currentTarget.dataset.f;
    this.setData({ current: f, list: this.filterBy(this.data.allList, f) });
  },

  async onTapItem(e) {
    const id = e.currentTarget.dataset.id;
    const aid = e.currentTarget.dataset.aid;
    try { await app.request({ url: '/messages/' + id + '/read', method: 'POST' }); } catch (e) {}
    if (aid) {
      wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + aid });
    } else {
      this.load();
    }
  },

  async onReadAll() {
    try {
      await app.request({ url: '/messages/read-all', method: 'POST' });
      wx.showToast({ title: '已全部标为已读', icon: 'success' });
      this.load();
    } catch (e) {}
  }
});
