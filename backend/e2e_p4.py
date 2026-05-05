"""P4 自测：成果上传 + 教师评阅 + 学时统计"""
import json, subprocess, io, os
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


def upload(filepath, token):
    boundary = "----ee2e" + os.urandom(4).hex()
    with open(filepath, "rb") as f:
        content = f.read()
    body = (
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="file"; filename="test.png"\r\n'
        f"Content-Type: image/png\r\n\r\n"
    ).encode() + content + f"\r\n--{boundary}--\r\n".encode()
    req = ur.Request(BASE + "/submissions/upload", data=body, method="POST", headers={
        "Authorization": "Bearer " + token,
        "Content-Type": f"multipart/form-data; boundary={boundary}"
    })
    with ur.urlopen(req) as r:
        return json.loads(r.read())


def check(name, expected, actual):
    global pass_count, fail_count
    if expected == actual: print(f"✅ {name}"); pass_count += 1
    else: print(f"❌ {name}  expected={expected!r} got={actual!r}"); fail_count += 1


def mysql(sql):
    subprocess.run(["mysql", "-uroot", "labor_edu", "-e", sql], check=True, capture_output=True)


# 准备环境：清空之前测试遗留
mysql("DELETE FROM submission WHERE activity_id=1 AND student_id IN (4,5,6)")
mysql("UPDATE user SET total_hours=18.5 WHERE id=4")

_, stu = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_001"})
STU = stu["data"]["token"]
_, stu2 = call("/auth/dev-login", "POST", {"mockOpenid": "mock_student_002"})
STU2 = stu2["data"]["token"]
_, tea = call("/auth/dev-login", "POST", {"mockOpenid": "mock_teacher_001"})
TEA = tea["data"]["token"]

print("--- 图片上传 ---")
# 创建 1x1 png
png_bytes = bytes.fromhex("89504E470D0A1A0A0000000D49484452000000010000000108060000001F15C4890000000D49444154789C626001000000050001FC0E5CDB0000000049454E44AE426082")
tmp = "/tmp/test_upload.png"
with open(tmp, "wb") as f: f.write(png_bytes)
r = upload(tmp, STU)
check("上传图片 code=0", 0, r["code"])
check("返回 URL 含 http", True, r["data"]["url"].startswith("http"))
IMG_URL = r["data"]["url"]

# 验证文件能下载回来
import urllib.request as ur2
try:
    with ur2.urlopen(IMG_URL) as resp:
        data = resp.read()
    check("上传的图片可访问", True, len(data) > 0)
except Exception as e:
    check("上传的图片可访问", True, False)

print("\n--- 学生提交 ---")
_, r = call("/submissions", "POST", {
    "activityId": 1, "content": "第一次参加植树活动，感触很深。",
    "images": [IMG_URL]
}, token=STU)
check("学生提交 code=0", 0, r["code"])
check("状态=pending", "pending", r["data"]["status"])
SUB_ID = r["data"]["id"]

# 再次提交应更新（不新建）
_, r2 = call("/submissions", "POST", {
    "activityId": 1, "content": "修改：这次更深入了。", "images": [IMG_URL]
}, token=STU)
check("重复提交覆盖（同一 id）", SUB_ID, r2["data"]["id"])

_, r = call("/submissions", "POST", {"activityId": 99, "content": "x"}, token=STU)
check("活动不存在应失败", -1, r["code"])

_, r = call("/submissions", "POST", {"activityId": 2, "content": "x"}, token=STU2)
check("未报名活动应失败", -1, r["code"])

print("\n--- 教师评阅 ---")
_, r = call("/submissions/pending", token=TEA)
check("待评阅列表 >=1", True, len(r["data"]) >= 1)

_, r = call("/submissions/" + str(SUB_ID) + "/review", "POST",
            {"score": 90, "comment": "态度认真，值得表扬。"}, token=TEA)
check("评阅 code=0", 0, r["code"])
check("status=reviewed", "reviewed", r["data"]["status"])
check("score=90", 90, r["data"]["score"])

# 学时加权：活动 1 hours=3，qualityFactor=1，score=90 → +2.7
_, me = call("/auth/me", token=STU)
check("学时由 18.5 增至 21.2", "21.2", str(me["data"]["totalHours"]))

# 评阅后再评阅应不重复加分（幂等）
_, r = call("/submissions/" + str(SUB_ID) + "/review", "POST",
            {"score": 95, "comment": "重评"}, token=TEA)
check("再评阅返回 code=0", 0, r["code"])
_, me2 = call("/auth/me", token=STU)
check("再评阅学时不重复叠加", "21.2", str(me2["data"]["totalHours"]))

_, r = call("/submissions/" + str(SUB_ID) + "/review", "POST",
            {"score": 120, "comment": "x"}, token=TEA)
check("分数越界失败", -1, r["code"])

_, r = call("/submissions/" + str(SUB_ID) + "/review", "POST",
            {"score": 80, "comment": "x"}, token=STU)
check("学生不能评阅", 403, r["code"])

print("\n--- 学生记录与分类 ---")
_, r = call("/stats/my-records", token=STU)
check("my-records 返回非空", True, len(r["data"]) >= 1)
rev = [x for x in r["data"] if x["status"] == "已认定"]
check("至少 1 条已认定", True, len(rev) >= 1)

_, r = call("/stats/my-categories", token=STU)
check("my-categories 返回非空", True, len(r["data"]) >= 1)

print("\n--- 教师工作台 ---")
_, r = call("/stats/teacher-dashboard", token=TEA)
check("工作台返回 activities>=1", True, r["data"]["activities"] >= 1)
check("weekly 长度=7", 7, len(r["data"]["weekly"]))

_, r = call("/stats/college-rank", token=TEA)
check("学院排行非空", True, len(r["data"]) >= 1)

_, r = call("/stats/attendance?activityId=1", token=TEA)
check("考勤名单非空", True, len(r["data"]) >= 1)

# 清理
mysql("DELETE FROM submission WHERE activity_id=1 AND student_id IN (4,5,6)")
mysql("UPDATE user SET total_hours=18.5 WHERE id=4")
os.remove(tmp)

print(f"\n{'='*40}\n✅ 通过 {pass_count}    ❌ 失败 {fail_count}")
exit(0 if fail_count == 0 else 1)
