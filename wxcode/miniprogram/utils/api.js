// utils/api.js - 后端接口封装
const app = getApp();

function req(url, method, data) {
  return app.request({ url, method: method || 'GET', data: data || {} });
}

module.exports = {
  // 活动
  activityList: (params) => {
    const q = [];
    if (params && params.category && params.category !== '全部') q.push('category=' + encodeURIComponent(params.category));
    if (params && params.status) q.push('status=' + params.status);
    return req('/activities' + (q.length ? '?' + q.join('&') : ''));
  },
  activityRecommended: () => req('/activities/recommended'),
  activityDetail: (id) => req('/activities/' + id),
  activityCreate: (data) => req('/activities', 'POST', data),
  activityMyTeaching: () => req('/activities/my-teaching'),
  activityMyEnrolled: () => req('/activities/my-enrolled'),
  activityEnroll: (id) => req('/activities/' + id + '/enroll', 'POST'),

  // 我
  me: () => req('/auth/me'),
  devLogin: (mockOpenid) => app.devLogin(mockOpenid),
};
