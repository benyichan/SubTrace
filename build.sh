#!/usr/bin/env bash
# 构建脚本（本机专用说明）：
# - 工具链在 ~/workspace/tools（JDK 17 / Android SDK / Gradle 8.7 / 本地 Maven 仓库）
# - 本机 Java 进程的 TCP 被策略拦截（other_tcp=Deny），Gradle daemon 的
#   client<->daemon 通信和联网下载依赖都会失败。因此这里用单 JVM 直接运行
#   GradleMain（参数与 gradle.properties 的 jvmargs 精确匹配 + instrumentation
#   javaagent，触发 launcher JVM 复用、不 fork daemon），依赖全部走本地仓库离线构建。
# - 在普通开发机上直接 ./gradlew assembleDebug 即可。
set -e
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/workspace/tools/jdk-17.0.21.1+2"
export ANDROID_HOME="$HOME/workspace/tools/android-sdk"
GRADLE_HOME="$HOME/workspace/tools/gradle-8.7"

run_gradle() {
  "$JAVA_HOME/bin/java" \
    -XX:MaxMetaspaceSize=256m \
    --add-opens=java.base/java.util=ALL-UNNAMED \
    --add-opens=java.base/java.lang=ALL-UNNAMED \
    --add-opens=java.base/java.lang.invoke=ALL-UNNAMED \
    --add-opens=java.prefs/java.util.prefs=ALL-UNNAMED \
    --add-opens=java.base/java.nio.charset=ALL-UNNAMED \
    --add-opens=java.base/java.net=ALL-UNNAMED \
    --add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED \
    -Xmx896m -Dfile.encoding=UTF-8 \
    -Duser.country=US -Duser.language=en -Duser.variant \
    -javaagent:"$GRADLE_HOME/lib/agents/gradle-instrumentation-agent-8.7.jar" \
    -cp "$GRADLE_HOME/lib/gradle-launcher-8.7.jar" \
    org.gradle.launcher.GradleMain "$@"
}

if [ ! -f gradlew ]; then
  run_gradle wrapper --gradle-version 8.7 --offline --console=plain -q
fi
run_gradle assembleDebug --offline --console=plain "$@"
