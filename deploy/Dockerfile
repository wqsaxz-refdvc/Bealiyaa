# ============================================================
# 智慧公安综合管理系统 · 后端镜像（多阶段构建）
# 构建上下文为工程根目录：docker build -f deploy/Dockerfile .
# ============================================================
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build

# 第一步只复制各模块 pom.xml，让依赖下载单独成层：业务代码改动时不会重新拉依赖
COPY backend/pom.xml backend/pom.xml
COPY backend/smart-police-common/pom.xml backend/smart-police-common/pom.xml
COPY backend/smart-police-system/pom.xml backend/smart-police-system/pom.xml
COPY backend/smart-police-biz/pom.xml backend/smart-police-biz/pom.xml
COPY backend/smart-police-warning/pom.xml backend/smart-police-warning/pom.xml
COPY backend/smart-police-analysis/pom.xml backend/smart-police-analysis/pom.xml
COPY backend/smart-police-admin/pom.xml backend/smart-police-admin/pom.xml
COPY docs/maven-settings-aliyun.xml docs/maven-settings-aliyun.xml
# go-offline 只为预热依赖；部分插件在源码缺失时可能失败，失败不影响后续真正构建
RUN mvn -B -ntp -f backend/pom.xml -s docs/maven-settings-aliyun.xml dependency:go-offline -DskipTests || true

COPY backend backend
RUN mvn -B -ntp -f backend/pom.xml -s docs/maven-settings-aliyun.xml clean package -DskipTests

# ------------------------------------------------------------
# 运行阶段：只带 JRE，不带编译工具链，镜像体积更小、攻击面更窄
# ------------------------------------------------------------
FROM eclipse-temurin:17-jre-jammy
ENV TZ=Asia/Shanghai
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
# 不用 root 跑应用：即使出现代码执行漏洞，攻击者拿到的也只是容器内的普通用户
RUN groupadd -r app && useradd -r -g app -s /sbin/nologin app \
    && mkdir -p /app/logs && chown -R app:app /app

# 用 --chown 在 COPY 阶段就改属主：先 COPY 再 RUN chown 会把 86 MB 的 jar
# 整份复制成新的一层，镜像白白多出约 90 MB
COPY --from=builder --chown=app:app /build/backend/smart-police-admin/target/smart-police-admin-1.0.0.jar /app/app.jar

USER app
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/api/actuator/health || exit 1

ENTRYPOINT ["java", \
            "-XX:+UseContainerSupport", \
            "-XX:MaxRAMPercentage=75.0", \
            "-Djava.security.egd=file:/dev/./urandom", \
            "-jar", "/app/app.jar"]