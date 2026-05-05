"""P3 签到自测：扫码 + 定位 + Haversine 全路径"""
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


def check(name, expected, actual):
    global pass_count, fail_count
    if expected == actual: print(f"✅ {name}"); pass_count += 1
    else: print(f"❌ {name}  expected={expected!r} got={actual!r}"); fail_count += 1


def mysql(sql):
    subprocess.run(["mysql", "-uroot", "labor_edu", "-e", sql], check=True, capture_output=True)


# Setup：活动1 只保留学生 4、6 报名（让学生 5 作为"未报名"测试对象）
mysql("DELETE FROM checkin_record WHERE student_id IN (4,5,6) AND activity_id=1")
mysql("DELETE FROM qr_code WHERE activity_id=1")
mysql("DELETE FROM enrollment WHERE activity_id=1")
mysql("INSERT INTO enrollment (activity_id, student_id, status) VALUES (1, 4, 'enrolled'), (1, 6, 'enrolled')")
mysql("UPDATE activity SET enrolled_count = 2 WHERE id=1")

_, t_stu = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_001"})
STU = t_stu["data"]["token"]
_, t_stu2 = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_002"})
STU2 = t_stu2["data"]["token"]
_, t_tea = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})
TEA = t_tea["data"]["token"]

print("--- 二维码 ---")
_, r = call("/checkin/qr", "POST", {"activityId": 1}, token=STU)
check("学生不能生成二维码", 403, r["code"])

_, r = call("/checkin/qr", "POST", {"activityId": 1}, token=TEA)
check("教师生成二维码 code=0", 0, r["code"])
QR = r["data"]["code"]
print(f"   qr code = {QR}")

_, r2 = call("/checkin/qr", "POST", {"activityId": 1}, token=TEA)
check("重复请求返回同一 code", QR, r2["data"]["code"])

print("\n--- 时间窗口 ---")
# qr_code 的 valid_from 基于活动 start_time-30min，activity 1 的 start 是 2026-04-23 14:00
# 当前日期是 2026-04-21，所以 now < valid_from
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.7520, "lng": 113.6250, "deviceId": "dev-1"}, token=STU)
check("未到签到时间应失败", -1, r["code"])
check("错误包含时间字样", True, "时间" in r["msg"])

# 把时间窗口调到现在
mysql("UPDATE qr_code SET valid_from=DATE_SUB(NOW(), INTERVAL 10 MINUTE), valid_to=DATE_ADD(NOW(), INTERVAL 2 HOUR) WHERE activity_id=1")

print("\n--- 无二维码 / 无效码 ---")
_, r = call("/checkin", "POST", {"code": "wrong-code", "lat": 34.75, "lng": 113.62, "deviceId": "d"}, token=STU)
check("无效二维码", -1, r["code"])

print("\n--- 未报名 ---")
# student2 未报名活动 1
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.7520, "lng": 113.6250, "deviceId": "d"}, token=STU2)
check("未报名应失败", -1, r["code"])
check("错误包含报名字样", True, "报名" in r["msg"])

print("\n--- 距离判定（Haversine）---")
# activity 1 在 (34.752, 113.625)，半径 100m
# 0.001 度 ≈ 111m，所以 34.754 距离约 222m → 超范围
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.754, "lng": 113.625, "deviceId": "d"}, token=STU)
check("超围栏应失败", -1, r["code"])
check("错误含米字样", True, "米" in r["msg"])

# 在围栏内 ~50m
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.7525, "lng": 113.6250, "deviceId": "d"}, token=STU)
check("围栏内签到成功", 0, r["code"])
check("返回 activityTitle", "校园绿化养护实践", r["data"]["activityTitle"])
check("距离 < 100m", True, r["data"]["distance"] < 100)
check("repeated=False", False, r["data"]["repeated"])

print("\n--- 防重复 ---")
_, r = call("/checkin", "POST", {"code": QR, "lat": 34.7525, "lng": 113.6250, "deviceId": "d"}, token=STU)
check("二次签到返回 repeated=True", True, r["data"]["repeated"])

print("\n--- 状态查询 ---")
_, r = call("/checkin/status?activityId=1", token=STU)
check("学生查自己签到状态 checkedIn=True", True, r["data"]["checkedIn"])

_, r = call("/checkin/status?activityId=99", token=STU)
check("未签到活动 checkedIn=False", False, r["data"]["checkedIn"])

print("\n--- 教师花名册 ---")
_, r = call("/checkin/roster?activityId=1", token=TEA)
check("roster 返回 2 条（2 名已报名）", 2, len(r["data"]))
check("花名册中学生1 已签到", True, any(x["studentId"] == 4 and x["checkedIn"] for x in r["data"]))
check("花名册中学生3 未签到", True, any(x["studentId"] == 6 and not x["checkedIn"] for x in r["data"]))

_, r = call("/checkin/roster?activityId=1", token=STU)
check("学生无权看花名册", 403, r["code"])

# 清理 + 还原 seed
mysql("DELETE FROM checkin_record WHERE student_id IN (4,5,6) AND activity_id=1")
mysql("DELETE FROM qr_code WHERE activity_id=1")
mysql("DELETE FROM enrollment WHERE activity_id=1")
mysql("INSERT INTO enrollment (activity_id, student_id, status) VALUES (1, 4, 'enrolled'), (1, 5, 'enrolled'), (1, 6, 'enrolled')")
mysql("UPDATE activity SET enrolled_count = 3 WHERE id=1")

print(f"\n{'=' * 40}\n✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
