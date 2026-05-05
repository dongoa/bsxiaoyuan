"""P2 后端 e2e 自测脚本"""
import json
import urllib.request as ur
import urllib.parse as up

BASE = "http://localhost:8088/api"
pass_count = 0
fail_count = 0


def call(path, method="GET", body=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = json.dumps(body).encode() if body else None
    req = ur.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with ur.urlopen(req) as r:
            return r.getcode(), json.loads(r.read())
    except ur.HTTPError as e:
        return e.code, json.loads(e.read())


def check(name, expected, actual):
    global pass_count, fail_count
    if expected == actual:
        print(f"✅ {name}")
        pass_count += 1
    else:
        print(f"❌ {name}  expected={expected!r} got={actual!r}")
        fail_count += 1


# 登录三个角色
_, stu = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_001"})
STU = stu["data"]["token"]
_, stu2 = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_002"})
STU2 = stu2["data"]["token"]
_, tea = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})
TEA = tea["data"]["token"]
_, adm = call("/auth/dev-login", "POST", {"mockOpenid": "mock_admin_001"})
ADM = adm["data"]["token"]

print("--- 登录与鉴权 ---")
_, r = call("/activities")
check("无 token 业务码=401", 401, r["code"])

_, r = call("/activities", token="xxx.yyy.zzz")
check("伪造 token 业务码=401", 401, r["code"])

_, r = call("/auth/me", token=STU)
check("/me 返回用户 role=student", "student", r["data"]["role"])

print("\n--- 活动列表 ---")
_, r = call("/activities", token=STU)
check("列表长度=4", 4, len(r["data"]))

_, r = call("/activities?category=" + up.quote("文化服务"), token=STU)
check("按分类过滤=1", 1, len(r["data"]))

_, r = call("/activities/recommended", token=STU)
check("推荐最多3条", True, len(r["data"]) <= 3)

print("\n--- 报名流程 ---")
_, r = call("/activities/2", token=STU2)
check("student2 初始未报名活动2", False, r["data"]["enrolled"])

_, r = call("/activities/2/enroll", "POST", token=STU2)
check("student2 报名活动2 成功", 0, r["code"])

_, r = call("/activities/2", token=STU2)
check("student2 报名后 enrolled=True", True, r["data"]["enrolled"])

_, r = call("/activities/2/enroll", "POST", token=STU2)
check("student2 重复报名应失败", -1, r["code"])

_, r = call("/activities/4/enroll", "POST", token=STU2)
check("学生报名 closed 活动失败", -1, r["code"])

_, r = call("/activities/1/enroll", "POST", token=TEA)
check("教师试图报名应失败", -1, r["code"])

print("\n--- 教师发布 ---")
_, r = call("/activities", "POST", {
    "title": "测试新活动",
    "category": "校园服务",
    "description": "自测脚本创建",
    "coverImage": "greenery",
    "locationName": "测试楼",
    "locationLat": 34.75, "locationLng": 113.625, "geoRadius": 100,
    "startTime": "2026-05-01 09:00:00",
    "endTime": "2026-05-01 12:00:00",
    "hours": 3, "quota": 30, "status": "open"
}, token=TEA)
check("教师发布活动 code=0", 0, r["code"])
new_id = r["data"]["id"] if r["code"] == 0 else None

if new_id:
    _, r = call("/activities", token=STU)
    ids = [a["id"] for a in r["data"]]
    check("学生侧能看到新活动", True, new_id in ids)

_, r = call("/activities", "POST", {"title": "x"}, token=STU)
check("学生发布活动应失败 (403)", 403, r["code"])

_, r = call("/activities/my-teaching", token=ADM)
check("管理员能看所有活动", True, len(r["data"]) >= 4)

_, r = call("/activities/my-teaching", token=TEA)
check("教师只看自己的活动", True, all(a["org"].startswith("路成钢") for a in r["data"]))

# 清理
if new_id:
    import subprocess
    subprocess.run(["mysql", "-uroot", "labor_edu", "-e", f"DELETE FROM activity WHERE id={new_id}"])
subprocess.run(["mysql", "-uroot", "labor_edu", "-e",
                "DELETE FROM enrollment WHERE activity_id=2 AND student_id=5"]) if new_id else None
import subprocess
subprocess.run(["mysql", "-uroot", "labor_edu", "-e",
                "DELETE FROM enrollment WHERE activity_id=2 AND student_id=5"])

print(f"\n{'=' * 40}")
print(f"✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
