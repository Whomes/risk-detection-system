FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# 复制 jar 包
COPY target/risk-detection-system-1.0.0.jar app.jar

# 复制配置文件（运行时可挂载覆盖）
COPY src/main/resources/application.yml /app/config/application.yml

# 环境变量
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC"
ENV SPRING_PROFILES_ACTIVE=prod

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# 暴露端口
EXPOSE 8080

# 启动命令
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar --spring.config.location=/app/config/"]
