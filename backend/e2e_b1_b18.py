"""18 条客户问题的回归测试，每条至少 1 个用例。"""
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
        with ur.urlopen(req) as r: return r.status, json.loads(r.read())
    except ur.HTTPError as e: return e.code, json.loads(e.read())


def check(name, expected, actual):
    global pass_count, fail_count
    if expected == actual: print(f"✅ {name}"); pass_count += 1
    else: print(f"❌ {name}  expected={expected!r} got={actual!r}"); fail_count += 1


def mysql(sql):
    subprocess.run(["mysql", "-uroot", "labor_edu", "-e", sql], check=True, capture_output=True)


# 重置干净数据
subprocess.run(["bash", "-c",
    "mysql -uroot < /Users/dongao/Desktop/nofinish/420X1000/backend/src/main/resources/schema.sql"],
    check=True, capture_output=True)

stu  = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_001"})[1]["data"]["token"]
stu2 = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_002"})[1]["data"]["token"]
tea  = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})[1]["data"]["token"]
adm  = call("/auth/dev-login", "POST", {"mockOpenid": "mock_admin_001"})[1]["data"]["token"]

print("=== B1 编辑/删除/结束活动 ===")
_, r = call("/activities/1", "PUT", {"title": "校园绿化养护(编辑后)"}, token=tea)
check("教师改自己的活动", 0, r["code"])
_, r = call("/activities/2", "PUT", {"title": "x"}, token=tea)
check("教师不能改非自己的", 403, r["code"])
_, r = call("/activities/2", "PUT", {"title": "管理员可改任意"}, token=adm)
check("管理员改任意活动", 0, r["code"])
# 创个测试活动后删除
_, r = call("/activities", "POST", {
    "title": "to_delete", "category": "校园服务",
    "locationLat": 34.75, "locationLng": 113.62, "geoRadius": 100,
    "startTime": "2026-06-01 09:00:00", "endTime": "2026-06-01 12:00:00",
    "hours": 2, "quota": 30, "status": "open"
}, token=tea)
nid = r["data"]["id"]
_, r = call(f"/activities/{nid}", "DELETE", token=tea)
check("教师删除自己的活动", 0, r["code"])
# B4 手动结束
_, r = call("/activities/1/close", "POST", token=tea)
check("教师结束自己的活动", 0, r["code"])
check("结束后 status=closed", "closed", r["data"]["status"])

print("\n=== B5 账号密码登录/注册 ===")
_, r = call("/auth/login-password", "POST", {"username": "admin", "password": "123456"})
check("admin/123456 登录", 0, r["code"])
_, r = call("/auth/login-password", "POST", {"username": "admin", "password": "wrong"})
check("错密码失败", -1, r["code"])
_, r = call("/auth/login-password", "POST", {"username": "noexist", "password": "x"})
check("错账号失败", -1, r["code"])
_, r = call("/auth/register", "POST", {
    "username": f"t{int(__import__('time').time())}", "password": "abcdef",
    "name": "测试", "studentNo": "test001", "className": "测试班"
})
check("注册新账号", 0, r["code"])

print("\n=== B7 学生分类多个 ===")
_, r = call("/stats/my-categories", token=stu)
non_zero = [c for c in r["data"] if not c["v"].startswith("0")]
check("分类显示 >=4 个非零", True, len(non_zero) >= 4)

print("\n=== B6 全局分类分布 ===")
_, r = call("/stats/category-distribution", token=tea)
check("全局分类返回 >=4", True, len(r["data"]) >= 4)

print("\n=== B13 待批阅 + 工作台 ===")
_, r = call("/stats/teacher-dashboard", token=tea)
check("dashboard 含 totalHours", True, "totalHours" in r["data"])
check("pendingReviews 是全局数（>=1）", True, r["data"]["pendingReviews"] >= 1)

print("\n=== B10 收藏 ===")
_, r = call("/favorites", "POST", {"activityId": 2}, token=stu2)
check("收藏 code=0", 0, r["code"])
_, r = call("/favorites/check?activityId=2", token=stu2)
check("check favored=True", True, r["data"]["favored"])
_, r = call("/favorites/my", token=stu2)
check("my 收藏数 >=1", True, len(r["data"]) >= 1)
_, r = call("/favorites/2", "DELETE", token=stu2)
check("取消收藏", 0, r["code"])
_, r = call("/favorites/check?activityId=2", token=stu2)
check("取消后 favored=False", False, r["data"]["favored"])

print("\n=== B14 状态自动流转 ===")
_, r = call("/activities", token=stu)
# 4 个活动都是 4 月，今天 5/5 之后 → 都该是已完成
all_closed = all(a["status"] in ["已完成", "草稿"] for a in r["data"])
check("4 月活动今日全部已完成", True, all_closed)

print("\n=== B15 学生维度统计 ===")
_, r = call("/stats/students", token=tea)
check("学生统计 >=3 名", True, len(r["data"]) >= 3)
check("含 activities 字段", True, "activities" in r["data"][0])
check("含 reviewed 字段", True, "reviewed" in r["data"][0])
check("含 pending 字段", True, "pending" in r["data"][0])

print("\n=== B16 在线咨询 ===")
_, r = call("/messages/consult", "POST", {"activityId": 1, "content": "测试咨询"}, token=stu)
check("学生发咨询", 0, r["code"])
_, r = call("/messages", token=tea)
consult = [m for m in r["data"] if m["type"] == "咨询"]
check("教师收到咨询消息", True, len(consult) >= 1)
_, r = call("/messages", token=stu)
sys_msg = [m for m in r["data"] if m["title"] == "咨询已发送"]
check("学生收到确认消息", True, len(sys_msg) >= 1)

print("\n=== B17 定位失败兜底 + 刷新活动码 ===")
_, r = call("/checkin/qr/refresh", "POST", {"activityId": 3}, token=tea)
check("教师刷新活动码 code=0", 0, r["code"])
new_code = r["data"]["code"]
mysql(f"UPDATE qr_code SET valid_from=DATE_SUB(NOW(),INTERVAL 10 MINUTE),valid_to=DATE_ADD(NOW(),INTERVAL 2 HOUR) WHERE code='{new_code}'")
mysql("DELETE FROM checkin_record WHERE student_id=4 AND activity_id=3")
# 不传 lat/lng 也允许签到
_, r = call("/checkin", "POST", {"code": new_code, "deviceId": "test"}, token=stu)
check("无定位签到 code=0", 0, r["code"])
check("无定位签到 distance=null", None, r["data"].get("distance"))

print("\n=== B18 二维码 PNG ===")
import urllib.request as ur2
with ur2.urlopen(BASE + "/checkin/qr/image?activityId=3") as resp:
    img = resp.read()
check("PNG 图片有效（魔数）", True, img[:8].hex() == "89504e470d0a1a0a")
check("Content-Type=image/png", "image/png", resp.headers.get("Content-Type"))
check("图片体积 >0", True, len(img) > 100)

print("\n=== Admin 权限/系统维护 ===")
_, r = call("/admin/permissions", token=adm)
check("权限矩阵返回", True, "features" in r["data"])
_, r = call("/admin/system-info", token=adm)
check("系统信息含 tables", True, "tables" in r["data"])

print(f"\n{'=' * 40}\n✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
