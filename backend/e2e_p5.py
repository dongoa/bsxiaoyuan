"""P5 自测：消息 + 管理员端 + 跨模块联动"""
import json, subprocess
import urllib.request as ur
import urllib.parse as up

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


# 清理并准备
mysql("DELETE FROM message WHERE user_id=5")
mysql("DELETE FROM submission WHERE activity_id=2 AND student_id=5")
mysql("DELETE FROM enrollment WHERE activity_id=2 AND student_id=5")
mysql("UPDATE user SET total_hours=12.0 WHERE id=5")

_, stu = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_002"})
STU = stu["data"]["token"]
_, tea = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})
TEA = tea["data"]["token"]
_, adm = call("/auth/dev-login", "POST", {"mockOpenid": "mock_admin_001"})
ADM = adm["data"]["token"]

print("--- 消息：报名触发 ---")
_, r = call("/messages/unread-count", token=STU)
initial_unread = r["data"]["count"]

_, r = call("/activities/2/enroll", "POST", token=STU)
check("学生2 报名活动2", 0, r["code"])

_, r = call("/messages/unread-count", token=STU)
check("报名后未读+1", initial_unread + 1, r["data"]["count"])

_, r = call("/messages", token=STU)
latest = r["data"][0]
check("最新消息类型=活动", "活动", latest["type"])
check("最新消息含报名成功字样", True, "报名成功" in latest["title"])

print("\n--- 消息：评阅触发 ---")
# 提交成果 → 评阅
_, r = call("/submissions", "POST", {"activityId": 2, "content": "测试", "images": []}, token=STU)
SUB_ID = r["data"]["id"]
_, r = call("/submissions/" + str(SUB_ID) + "/review", "POST",
            {"score": 85, "comment": "不错"}, token=TEA)
check("评阅成功", 0, r["code"])

_, r = call("/messages", token=STU)
review_msg = [m for m in r["data"] if m["type"] == "评阅"]
check("学生收到评阅消息", True, len(review_msg) >= 1)
check("评阅消息含分数", True, "85" in review_msg[0]["sub"])

print("\n--- 消息：标记已读 ---")
_, r = call("/messages/read-all", "POST", token=STU)
check("全部标已读 code=0", 0, r["code"])
_, r = call("/messages/unread-count", token=STU)
check("未读=0", 0, r["data"]["count"])

print("\n--- 管理员：用户管理 ---")
_, r = call("/admin/users", token=ADM)
check("admin 能列用户", True, len(r["data"]) >= 6)

_, r = call("/admin/users?role=student", token=ADM)
check("按 role 过滤学生", True, all(u["role"] == "student" for u in r["data"]))

_, r = call("/admin/users?keyword=" + up.quote("陈"), token=ADM)
check("按关键词搜索", True, any("陈" in u["name"] for u in r["data"]))

_, r = call("/admin/users", token=TEA)
check("教师无权列用户", 403, r["code"])

print("\n--- 管理员：创建用户 ---")
_, r = call("/admin/users", "POST", {
    "role": "student", "name": "测试学生",
    "studentNo": "999900001", "className": "测试班",
    "college": "智能感知与仪器学院"
}, token=ADM)
check("创建用户 code=0", 0, r["code"])
NEW_UID = r["data"]["id"]

print("\n--- 管理员：批量导入 ---")
_, r = call("/admin/users/batch-import", "POST", {
    "csv": "999900002,测试学生B,测试班\n999900003,测试学生C,测试班\n999900001,重复学号,测试班"
}, token=ADM)
check("批量导入 imported=2", 2, r["data"]["imported"])
check("批量导入 skipped=1（学号重复）", 1, r["data"]["skipped"])

print("\n--- 管理员：全局统计 ---")
_, r = call("/admin/overview", token=ADM)
check("overview 含 students", True, "students" in r["data"])
check("overview 含 activities", True, "activities" in r["data"])
check("overview 含 pending", True, "pending" in r["data"])

_, r = call("/admin/overview", token=TEA)
check("教师无权看 overview", 403, r["code"])

print("\n--- 管理员：删除用户 ---")
_, r = call("/admin/users/" + str(NEW_UID), "DELETE", token=ADM)
check("删除用户 code=0", 0, r["code"])

_, r = call("/admin/users/1", "DELETE", token=ADM)
check("不能删除管理员自己", -1, r["code"])

# 清理
mysql("DELETE FROM user WHERE student_no IN ('999900001','999900002','999900003')")
mysql("DELETE FROM message WHERE user_id=5")
mysql("DELETE FROM submission WHERE activity_id=2 AND student_id=5")
mysql("DELETE FROM enrollment WHERE activity_id=2 AND student_id=5")
mysql("UPDATE activity SET enrolled_count=(SELECT COUNT(*) FROM enrollment WHERE activity_id=2 AND status='enrolled') WHERE id=2")
mysql("UPDATE user SET total_hours=12.0 WHERE id=5")

print(f"\n{'='*40}\n✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
