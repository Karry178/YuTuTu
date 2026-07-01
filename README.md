# YuTuTu - 鱼图图

智能图片管理平台 - 基于 Vue 3 + Spring Boot 的企业级全栈项目

## � 项目简介

YuTuTu 是一个功能完善的智能图片管理平台，支持图片上传、在线编辑、智能分析、空间管理、团队协作等功能。采用前后端分离架构，适合学习企业级项目开发。

## ✨ 核心功能

### 图片管理
- 📤 **多种上传方式**：支持本地上传、URL 上传、批量抓取
- ✂️ **在线编辑**：图片裁剪、AI 智能扩图（阿里云 AI）
- 🎨 **智能搜索**：按颜色搜索、以图搜图、标签分类
- 🔍 **图片审核**：管理员审核机制，保障内容质量

### 空间管理
- 🏢 **多级空间**：支持个人空间、团队空间，不同等级配额
- 👥 **权限控制**：基于 Sa-Token 的细粒度权限管理
- 📊 **数据分析**：空间使用率、分类统计、标签分析、用户行为分析
- � **实时协作**：WebSocket 实现多人协同编辑

### 技术亮点
- 🚀 **分库分表**：Apache ShardingSphere 实现空间图片分表
- ⚡ **高性能队列**：Disruptor 无锁队列处理 WebSocket 消息
- 💾 **多级缓存**：Redis + Caffeine 本地缓存
- 📦 **对象存储**：腾讯云 COS 存储图片资源
- 🔐 **会话管理**：Spring Session + Redis 分布式会话

## � 项目结构

```
YuTuTu/
├── Yu-picture-backend/              # 后端项目（Spring Boot）
│   ├── src/main/java/
│   │   └── com/yupi/yupicturebackend/
│   │       ├── annotation/          # 自定义注解
│   │       ├── aop/                 # AOP 切面
│   │       ├── api/                 # 第三方 API 封装
│   │       │   ├── aliyunai/        # 阿里云 AI 扩图
│   │       │   └── imagesearch/     # 图片搜索（百度、360）
│   │       ├── config/              # 配置类
│   │       ├── controller/          # 控制器层
│   │       ├── exception/           # 异常处理
│   │       ├── manager/             # 业务管理层
│   │       │   ├── auth/            # 权限管理（Sa-Token）
│   │       │   ├── sharding/        # 分库分表
│   │       │   ├── upload/          # 上传管理
│   │       │   └── websocket/       # WebSocket 协同编辑
│   │       ├── mapper/              # MyBatis-Plus Mapper
│   │       ├── model/               # 数据模型
│   │       │   ├── dto/             # 数据传输对象
│   │       │   ├── entity/          # 实体类
│   │       │   ├── enums/           # 枚举类
│   │       │   └── vo/              # 视图对象
│   │       ├── service/             # 服务层
│   │       └── utils/               # 工具类
│   ├── src/main/resources/
│   │   ├── application.yml          # 主配置文件
│   │   ├── application-local.yml    # 本地配置（需自行创建）
│   │   └── generator/mapper/        # MyBatis XML 映射
│   └── pom.xml
│
├── yu-picture-frontend/             # 前端项目（Vue 3 + TypeScript）
│   ├── src/
│   │   ├── api/                     # API 接口
│   │   ├── assets/                  # 静态资源
│   │   ├── components/              # 组件
│   │   │   ├── analyze/             # 数据分析组件
│   │   │   └── ...
│   │   ├── constants/               # 常量定义
│   │   ├── pages/                   # 页面
│   │   │   ├── admin/               # 管理员页面
│   │   │   └── user/                # 用户页面
│   │   ├── router/                  # 路由配置
│   │   ├── stores/                  # Pinia 状态管理
│   │   └── utils/                   # 工具函数
│   └── package.json
│
└── README.md
```

## 🚀 技术栈

### 后端技术
- **核心框架**: Spring Boot 2.6.13
- **开发语言**: Java 11
- **数据库**: MySQL 8.0
- **ORM 框架**: MyBatis-Plus 3.5.14
- **缓存**: Redis + Caffeine
- **权限认证**: Sa-Token 1.39.0
- **分库分表**: Apache ShardingSphere 5.2.0
- **对象存储**: 腾讯云 COS
- **AI 服务**: 阿里云 AI 扩图
- **实时通信**: WebSocket + Disruptor 3.4.2
- **接口文档**: Knife4j 4.4.0
- **工具库**: Hutool 5.8.41、Jsoup 1.15.3
- **构建工具**: Maven

### 前端技术
- **核心框架**: Vue 3.5.22
- **开发语言**: TypeScript 5.9
- **构建工具**: Vite 7.1.11
- **UI 框架**: Ant Design Vue 4.2.6
- **路由管理**: Vue Router 4.6.3
- **状态管理**: Pinia 3.0.3
- **HTTP 客户端**: Axios 1.13.1
- **图表库**: ECharts 5.0.1 + vue-echarts 7.0.1
- **图片处理**: vue-cropper 1.1.4
- **代码规范**: ESLint + Prettier

## 📦 快速开始

### 环境要求

- **后端**：JDK 11+、Maven 3.6+、MySQL 8.0+、Redis 5.0+
- **前端**：Node.js 20.19+ 或 22.12+、npm 或 yarn

### 数据库配置

1. 创建数据库：
```sql
CREATE DATABASE yu_picture CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

2. 执行 SQL 脚本：
```bash
# 导入表结构
mysql -u root -p yu_picture < Yu-picture-backend/sql/create_table.sql
```

### 后端启动

1. 配置文件：
```bash
cd Yu-picture-backend/src/main/resources
cp application-local.yml.example application-local.yml
```

2. 修改 `application-local.yml`，配置数据库、Redis、腾讯云 COS 等信息

3. 启动项目：
```bash
cd Yu-picture-backend
mvn clean install
mvn spring-boot:run
```

4. 访问接口文档：http://localhost:8123/api/doc.html

### 前端启动

1. 安装依赖：
```bash
cd yu-picture-frontend
npm install
```

2. 启动开发服务器：
```bash
npm run dev
```

3. 访问前端页面：http://localhost:5173

### 其他命令

```bash
# 前端
npm run build          # 构建生产版本
npm run type-check     # 类型检查
npm run lint           # 代码检查
npm run format         # 代码格式化
npm run openapi        # 生成 API 接口代码

# 后端
mvn clean package      # 打包项目
mvn test               # 运行测试
```

## 📝 开发说明

### 端口配置
- 后端服务：`8123`（上下文路径：`/api`）
- 前端服务：`5173`
- MySQL：`3306`
- Redis：`6379`

### 重要配置

1. **分库分表**：新增空间时需要手动创建对应的分表，并在 `application.yml` 中配置
2. **对象存储**：需要配置腾讯云 COS 的 SecretId、SecretKey、Bucket 等信息
3. **AI 扩图**：需要配置阿里云 AI 的 API Key
4. **跨域配置**：已在 `CorsConfig.java` 中配置 CORS 支持

### 权限说明

- **普通用户**：可以管理个人空间和图片
- **管理员**：可以审核图片、管理所有空间和用户
- **空间成员**：根据角色（管理员/编辑/查看者）拥有不同权限

## 🎯 核心业务流程

### 图片上传流程
1. 用户选择上传方式（文件/URL/批量）
2. 后端校验文件格式、大小、空间配额
3. 上传到腾讯云 COS
4. 提取图片信息（尺寸、颜色、标签）
5. 根据空间 ID 分表存储
6. 返回图片信息给前端

### 协同编辑流程
1. 用户打开图片编辑页面，建立 WebSocket 连接
2. 用户编辑操作通过 WebSocket 发送到服务器
3. Disruptor 队列异步处理编辑事件
4. 广播编辑消息给同一图片的其他在线用户
5. 前端实时更新编辑状态

### 空间分析流程
1. 用户请求空间分析数据
2. 后端从对应分表查询图片数据
3. 聚合统计（使用量、分类、标签、用户行为）
4. 返回分析结果，前端 ECharts 可视化展示

## 🔧 常见问题

### 1. 分库分表相关
**问题**：新建空间后图片无法上传
**解决**：需要手动创建对应的分表，并在 `application.yml` 的 `actual-data-nodes` 中添加表名

### 2. 对象存储相关
**问题**：图片上传失败
**解决**：检查腾讯云 COS 配置是否正确，Bucket 权限是否开放

### 3. WebSocket 连接失败
**问题**：协同编辑无法使用
**解决**：检查 WebSocket 端口是否开放，前端 WebSocket URL 是否正确

## 👨‍💻 作者

Karry178

## 📄 许可证

MIT License

