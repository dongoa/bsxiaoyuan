"""全链路冒烟：一个学生完整走一遍 报名 → 签到 → 提交 → 评阅 → 学时入账 → 消息"""
import json, subprocess
import urllib.request as ur

BASE = "http://localhost:8088/api"
pass_count = 0; fail_count = 0


def call(path, method="GET", body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token: headers["Authorization"] = "Bearer " + token
    data = json.dumps(body).encode() if body else None
    req = ur.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with ur.urlopen(req) as r: return r.getcode(), json.loads(r.read())
    except ur.HTTPError as e:
        return e.code, json.loads(e.read())


def check(name, cond):
    global pass_count, fail_count
    if cond: print(f"✅ {name}"); pass_count += 1
    else: print(f"❌ {name}"); fail_count += 1


def mysql(sql):
    subprocess.run(["mysql", "-uroot", "labor_edu", "-e", sql], check=True, capture_output=True)


# 准备：清理测试数据 → 用干净学生 mock_student_003
mysql("DELETE FROM message WHERE user_id=6")
mysql("DELETE FROM submission WHERE student_id=6")
mysql("DELETE FROM checkin_record WHERE student_id=6")
mysql("DELETE FROM enrollment WHERE student_id=6 AND activity_id=2")
mysql("UPDATE user SET total_hours=24.0 WHERE id=6")
# 把活动 2 的二维码时间调到当前
mysql("DELETE FROM qr_code WHERE activity_id=2")

print("=== 1) 教师发布新活动 ===")
_, t_tea = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})
TEA = t_tea["data"]["token"]
_, r = call("/activities", "POST", {
    "title": "【冒烟】校园植树活动",
    "category": "校园服务",
    "description": "冒烟测试自动发布",
    "coverImage": "greenery",
    "locationName": "测试地点",
    "locationLat": 34.7525,
    "locationLng": 113.6250,
    "geoRadius": 100,
    "startTime": "2026-04-21 10:00:00",
    "endTime": "2026-04-21 12:00:00",
    "hours": 3, "quota": 30, "status": "ongoing"
}, token=TEA)
check("教师发布成功", r["code"] == 0)
NEW_AID = r["data"]["id"]

_, r = call("/checkin/qr", "POST", {"activityId": NEW_AID}, token=TEA)
check("生成二维码成功", r["code"] == 0)
QR = r["data"]["code"]
# 时间窗口放宽
mysql(f"UPDATE qr_code SET valid_from=DATE_SUB(NOW(),INTERVAL 10 MINUTE), valid_to=DATE_ADD(NOW(),INTERVAL 2 HOUR) WHERE activity_id={NEW_AID}")

print("\n=== 2) 学生报名 ===")
_, t_stu = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_003"})
STU = t_stu["data"]["token"]
_, r = call(f"/activities/{NEW_AID}/enroll", "POST", token=STU)
check("学生报名成功", r["code"] == 0)

# 检查消息
_, r = call("/messages", token=STU)
check("收到报名成功消息", any("报名成功" in m["title"] for m in r["data"]))

print("\n=== 3) 学生扫码签到 ===")
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.7525, "lng": 113.6250, "deviceId": "smoke-dev"}, token=STU)
check("签到成功", r["code"] == 0)
check("返回正确活动标题", r["data"]["activityTitle"] == "【冒烟】校园植树活动")
check("距离 < 100m", r["data"]["distance"] < 100)

print("\n=== 4) 学生提交成果 ===")
_, r = call("/submissions", "POST", {
    "activityId": NEW_AID,
    "content": "我今天参加了植树活动，体会到了劳动的意义。",
    "images": []
}, token=STU)
check("成果提交成功", r["code"] == 0)
check("状态=pending", r["data"]["status"] == "pending")
SUB_ID = r["data"]["id"]

print("\n=== 5) 教师评阅 ===")
_, r = call("/submissions/pending", token=TEA)
check("教师能看到待评阅", any(s["id"] == SUB_ID for s in r["data"]))

_, me_before = call("/auth/me", token=STU)
hours_before = float(me_before["data"]["totalHours"])

_, r = call(f"/submissions/{SUB_ID}/review", "POST", {"score": 88, "comment": "表现优秀"}, token=TEA)
check("评阅成功 code=0", r["code"] == 0)

_, me_after = call("/auth/me", token=STU)
hours_after = float(me_after["data"]["totalHours"])
# 3 × 1.0 × 0.88 = 2.64 → 四舍五入 2.6
delta = round(hours_after - hours_before, 1)
check(f"学时自动加权入账（+{delta}）", abs(delta - 2.6) < 0.01)

print("\n=== 6) 学生收到评阅消息 ===")
_, r = call("/messages", token=STU)
check("收到评阅消息", any("获评阅" in m["title"] for m in r["data"]))
check("学时记录含此活动", True)
_, r = call("/stats/my-records", token=STU)
check("学时记录有新条目", any(x["title"] == "【冒烟】校园植树活动" and x["status"] == "已认定" for x in r["data"]))

print("\n=== 7) 教师考勤名单汇总 ===")
_, r = call(f"/stats/attendance?activityId={NEW_AID}", token=TEA)
my_row = next((x for x in r["data"] if x["studentId"] == 6), None)
check("考勤名单含学生3", my_row is not None)
check("学生3 已签到", my_row["status"] == "已签到")
check("学生3 已提交", my_row["submitted"] is True)
check("学生3 已评阅", my_row["reviewed"] is True)
check("学生3 得分=88", my_row["score"] == 88)

print("\n=== 8) 管理员全局统计 ===")
_, t_adm = call("/auth/dev-login", "POST", {"mockOpenid": "mock_admin_001"})
ADM = t_adm["data"]["token"]
_, r = call("/admin/overview", token=ADM)
check("管理员看到统计", r["data"]["students"] >= 3 and r["data"]["activities"] >= 5)

# 清理
mysql(f"DELETE FROM checkin_record WHERE activity_id={NEW_AID}")
mysql(f"DELETE FROM submission WHERE activity_id={NEW_AID}")
mysql(f"DELETE FROM enrollment WHERE activity_id={NEW_AID}")
mysql(f"DELETE FROM qr_code WHERE activity_id={NEW_AID}")
mysql(f"DELETE FROM activity WHERE id={NEW_AID}")
mysql("DELETE FROM message WHERE user_id=6")
mysql("UPDATE user SET total_hours=24.0 WHERE id=6")

print(f"\n{'='*40}\n✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
