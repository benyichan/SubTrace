// 本地预下载仓库（仅 hasaki 的 VM 需要：该机 Java 进程 TCP 被策略拦截，
// 依赖由 tools-gen/prefetch-deps.py 预先抓到 ../tools/local-maven）。
// 普通开发机上该目录不存在，自动跳过，依赖走 google()/mavenCentral()。
pluginManagement {
    repositories {
        val localMaven = java.io.File(settingsDir, "../tools/local-maven")
        if (localMaven.exists()) {
            maven { url = uri(localMaven) }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val localMaven = java.io.File(rootDir, "../tools/local-maven")
        if (localMaven.exists()) {
            maven { url = uri(localMaven) }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "SubTrace"
include(":app")
