# 墨动空间 MODONG - App 接口接入文档

## 一、接口基址配置

```json
{
  "apiBaseUrl": "http://192.168.2.196:3000/api/v1",
  "healthCheck": "http://192.168.2.196:3000/api/v1/health",
  "openApiSpec": "http://192.168.2.196:3000/api/v1/openapi.json",
  "onlineDocs": "http://192.168.2.196:3000/api-docs.html"
}
```

---

## 二、快速验证

在 App 中调用健康检查接口确认连通性：

```http
GET http://192.168.2.196:3000/api/v1/health
```

**成功响应：**
```json
{
  "ok": true,
  "service": "modong-mobile-api",
  "version": "1.1.0",
  "storage": "mysql",
  "verificationChannel": "email",
  "timestamp": "2026-12-30T06:00:30.018Z"
}
```

---

## 三、认证方式

- **鉴权方式**：Bearer Token
- **请求头格式**：`Authorization: Bearer <TOKEN>`
- **Token 有效期**：7 天
- **Token 失效场景**：重置密码或退出登录后旧令牌立即失效

---

## 四、认证与账号接口

### 4.1 发送邮箱验证码

```http
POST /api/v1/auth/send-code
Content-Type: application/json
```

**请求体（注册验证）：**
```json
{
  "email": "user@example.com",
  "purpose": "register"
}
```

**请求体（登录/重置密码）：**
```json
{
  "phone": "13800138000",
  "purpose": "login"
}
```

**说明：**
- `purpose` 可选值：`register`、`login`、`reset_password`
- 同邮箱+用途 60 秒冷却、5 分钟有效、最多 5 次错误校验

---

### 4.2 手机号注册

```http
POST /api/v1/auth/register
Content-Type: application/json
```

**请求体：**
```json
{
  "phone": "13800138000",
  "email": "user@example.com",
  "code": "482910",
  "password": "Modong2026",
  "nickname": "林舟"
}
```

**密码要求：** 8–64 位，同时包含字母与数字

**成功响应：**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "id": "user_001",
    "phone": "13800138000",
    "nickname": "林舟",
    "email": "user@example.com"
  }
}
```

---

### 4.3 手机号登录

```http
POST /api/v1/auth/login
Content-Type: application/json
```

**方式一：手机号 + 密码登录**
```json
{
  "phone": "13800138000",
  "loginType": "password",
  "password": "Modong2026"
}
```

**方式二：手机号 + 邮箱验证码登录**
```json
{
  "phone": "13800138000",
  "loginType": "code",
  "code": "123456"
}
```

**成功响应：**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "id": "user_001",
    "phone": "13800138000",
    "nickname": "林舟",
    "email": "user@example.com"
  }
}
```

---

### 4.4 忘记密码

```http
POST /api/v1/auth/forgot-password
Content-Type: application/json
```

**请求体：**
```json
{
  "phone": "13800138000",
  "code": "123456",
  "newPassword": "NewModong2026"
}
```

---

### 4.5 获取当前用户信息

```http
GET /api/v1/auth/me
Authorization: Bearer <TOKEN>
```

---

### 4.6 刷新令牌

```http
POST /api/v1/auth/refresh
Authorization: Bearer <TOKEN>
```

---

### 4.7 退出登录

```http
POST /api/v1/auth/logout
Authorization: Bearer <TOKEN>
```

---

## 五、训练计划接口

### 5.1 获取训练计划列表

```http
GET /api/v1/training-plans?status=active&goalType=strength
Authorization: Bearer <TOKEN>
```

**查询参数：**
- `status`：可选，筛选状态
- `goalType`：可选，筛选目标类型

---

### 5.2 获取单个训练计划详情

```http
GET /api/v1/training-plans/:id
Authorization: Bearer <TOKEN>
```

---

### 5.3 新增训练计划

```http
POST /api/v1/training-plans
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "title": "增肌计划",
  "goalType": "strength",
  "frequency": 3,
  "items": [
    {
      "name": "卧推",
      "sets": 4,
      "reps": 8,
      "weight": 60
    }
  ]
}
```

---

### 5.4 更新训练计划

```http
PATCH /api/v1/training-plans/:id
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "title": "新标题",
  "status": "active",
  "frequency": 4
}
```

---

### 5.5 删除训练计划

```http
DELETE /api/v1/training-plans/:id
Authorization: Bearer <TOKEN>
```

---

## 六、训练记录接口

### 6.1 获取力量与拉伸记录

```http
GET /api/v1/workouts/strength-stretch?type=strength&startDate=2026-12-01&endDate=2026-12-30
Authorization: Bearer <TOKEN>
```

**查询参数：**
- `type`：`strength` 或 `stretch`
- `startDate`：开始日期（YYYY-MM-DD）
- `endDate`：结束日期（YYYY-MM-DD）

---

### 6.2 新增力量/拉伸记录

```http
POST /api/v1/workouts/strength-stretch
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "type": "strength",
  "date": "2026-12-30",
  "exercises": [
    {
      "name": "卧推",
      "sets": 4,
      "reps": 8,
      "weight": 60
    }
  ],
  "duration": 60,
  "calories": 350
}
```

**说明：** 服务端自动计算总容量与热量

---

### 6.3 删除力量/拉伸记录

```http
DELETE /api/v1/workouts/strength-stretch/:id
Authorization: Bearer <TOKEN>
```

---

### 6.4 获取有氧训练记录

```http
GET /api/v1/workouts/cardio?mode=running&startDate=2026-12-01&endDate=2026-12-30
Authorization: Bearer <TOKEN>
```

**查询参数：**
- `mode`：运动模式（running/cycling/swimming 等）
- `startDate`：开始日期
- `endDate`：结束日期

---

### 6.5 新增有氧记录

```http
POST /api/v1/workouts/cardio
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "mode": "running",
  "date": "2026-12-30",
  "distance": 5.0,
  "duration": 30
}
```

**说明：** 服务端自动计算配速 `paceMinPerKm`

---

### 6.6 删除有氧记录

```http
DELETE /api/v1/workouts/cardio/:id
Authorization: Bearer <TOKEN>
```

---

## 七、数据统计接口

### 7.1 获取统计概览

```http
GET /api/v1/stats/overview?range=7d
Authorization: Bearer <TOKEN>
```

**查询参数：**
- `range`：时间范围，可选 `7d`、`30d`、`90d`

**成功响应：**
```json
{
  "totalWorkouts": 15,
  "totalDuration": 720,
  "totalCalories": 4500,
  "currentStreak": 5,
  "weightChange": -2.5,
  "trends": [...]
}
```

---

## 八、体重数据接口

### 8.1 获取体重历史

```http
GET /api/v1/metrics/weight
Authorization: Bearer <TOKEN>
```

**成功响应：**
```json
{
  "records": [...],
  "latest": {
    "weight": 70.5,
    "bodyFat": 18.5,
    "date": "2026-12-30"
  },
  "deltaKg": -2.5
}
```

---

### 8.2 新增/更新体重记录

```http
POST /api/v1/metrics/weight
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "weight": 70.5,
  "bodyFat": 18.5,
  "date": "2026-12-30"
}
```

**说明：** 同用户同日唯一，重复提交会覆盖更新

---

### 8.3 删除体重记录

```http
DELETE /api/v1/metrics/weight/:id
Authorization: Bearer <TOKEN>
```

---

## 九、每日目标接口

### 9.1 获取每日目标

```http
GET /api/v1/goals/daily?date=2026-12-30
Authorization: Bearer <TOKEN>
```

**查询参数：**
- `date`：日期（YYYY-MM-DD），默认今天

---

### 9.2 设置/更新每日目标

```http
PUT /api/v1/goals/daily
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "calories": 500,
  "duration": 60,
  "distance": 5.0,
  "steps": 10000,
  "strengthVolume": 5000
}
```

---

### 9.3 同步当日实际步数

```http
PATCH /api/v1/goals/daily/progress
Authorization: Bearer <TOKEN>
Content-Type: application/json
```

**请求体：**
```json
{
  "steps": 8500
}
```

---

## 十、错误响应格式

所有接口错误统一返回：

```json
{
  "code": "INVALID_CREDENTIALS",
  "message": "手机号或密码错误"
}
```

**常见错误码：**
- `UNAUTHORIZED`：未登录或 Token 失效
- `INVALID_CREDENTIALS`：账号密码错误
- `VERIFICATION_CODE_EXPIRED`：验证码过期
- `VERIFICATION_CODE_COOLDOWN`：验证码冷却中
- `USER_NOT_FOUND`：用户不存在
- `PHONE_ALREADY_REGISTERED`：手机号已注册

---

## 十一、App 接入示例代码

### JavaScript/TypeScript 示例

```typescript
const API_BASE = 'http://192.168.2.196:3000/api/v1';

// 1. 登录获取 Token
async function login(phone: string, password: string) {
  const res = await fetch(`${API_BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ phone, loginType: 'password', password })
  });
  const data = await res.json();
  // 保存 token 到本地存储
  localStorage.setItem('token', data.token);
  return data;
}

// 2. 获取用户信息
async function getUserInfo() {
  const token = localStorage.getItem('token');
  const res = await fetch(`${API_BASE}/auth/me`, {
    headers: { 'Authorization': `Bearer ${token}` }
  });
  return await res.json();
}

// 3. 获取训练计划
async function getTrainingPlans() {
  const token = localStorage.getItem('token');
  const res = await fetch(`${API_BASE}/training-plans`, {
    headers: { 'Authorization': `Bearer ${token}` }
  });
  return await res.json();
}

// 4. 新增训练记录
async function addWorkout(workoutData: any) {
  const token = localStorage.getItem('token');
  const res = await fetch(`${API_BASE}/workouts/strength-stretch`, {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json'
    },
    body: JSON.stringify(workoutData)
  });
  return await res.json();
}
```

---

## 十二、注意事项

1. **网络要求**：确保手机/平板与服务器在同一局域网
2. **防火墙**：确保服务器防火墙允许 3000 端口入站
3. **Token 管理**：Token 有效期 7 天，建议实现自动刷新机制
4. **验证码**：生产环境使用真实邮箱验证码，开发环境可能返回 `debugCode`
5. **数据格式**：所有请求和响应均为 JSON 格式（`Content-Type: application/json`）

---

## 十三、调试工具

- **在线接口文档**：http://192.168.2.196:3000/api-docs.html
- **OpenAPI 规范**：http://192.168.2.196:3000/api/v1/openapi.json
- **健康检查**：http://192.168.2.196:3000/api/v1/health