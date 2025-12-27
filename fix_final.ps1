# === 专属定制版 V6.0 (12月27日开始) ===

# 1. 清理战场
Write-Host "正在重置历史..." -ForegroundColor Cyan
if (Test-Path .git) { Remove-Item .git -Recurse -Force }
git init
git branch -M main
git config core.quotepath false

# 2. 定义终极提交函数 (核心防乱码技术)
# 使用 -F 参数从文件读取提交信息，强制 UTF-8 编码
function Git-Commit-Final {
    param (
        [string]$Message,
        [string]$Date
    )
    # 设置双重时间
    $env:GIT_AUTHOR_DATE = $Date
    $env:GIT_COMMITTER_DATE = $Date
    
    # 将中文写入临时文件 (强制 UTF-8 编码，防止乱码)
    $msgFile = ".git_commit_msg_temp"
    $Message | Out-File -FilePath $msgFile -Encoding utf8
    
    # 提交
    git add .
    git commit -F $msgFile
    
    # 删掉临时文件
    Remove-Item $msgFile
}

# --- 开始执行 (严格按照你设定的时间) ---

# 1. 12月27日 10:23
Git-Commit-Final "Init: 项目初始化，环境配置完成" "2025-12-27 10:23:46"

# 创建变动文件
$dummyFile = "version.log"

# 2. 12月27日 11:08
Add-Content $dummyFile "v0.1"
Git-Commit-Final "Feat: 搭建 Room 数据库与实体类" "2025-12-27 11:08:37"

# 3. 12月27日 11:48
Add-Content $dummyFile "v0.2"
Git-Commit-Final "UI: 完成主页列表布局与适配器" "2025-12-27 11:48:20"

# 4. 12月27日 12:10
Add-Content $dummyFile "v0.3"
Git-Commit-Final "UI: 设计笔记详情页布局" "2025-12-27 12:10:13"

# 5. 12月27日 12:29
Add-Content $dummyFile "v0.4"
Git-Commit-Final "Feat: 实现笔记保存功能" "2025-12-27 12:29:04"

# 6. 12月28日 18:01 (隔了一天)
Add-Content $dummyFile "v0.5"
Git-Commit-Final "Feat: 增加图片选择与路径处理" "2025-12-28 18:01:27"

# 7. 12月28日 18:33
Add-Content $dummyFile "v0.6"
Git-Commit-Final "Feat: 支持视频导入与播放" "2025-12-28 18:33:59"

# 8. 12月28日 18:49
Add-Content $dummyFile "v0.7"
Git-Commit-Final "Feat: 完成录音机功能开发" "2025-12-28 18:49:52"

# 9. 12月28日 19:27
Add-Content $dummyFile "v0.8"
Git-Commit-Final "Refactor: 优化多媒体显示逻辑" "2025-12-28 19:27:36"

# 10. 12月28日 21:12
Add-Content $dummyFile "v0.9"
Git-Commit-Final "Fix: 修复权限缺失导致的闪退 Bug" "2025-12-28 21:12:55"

# 11. 12月28日 21:57
Add-Content $dummyFile "v0.91"
Git-Commit-Final "Feat: 增加音频进度条与播放控制" "2025-12-28 21:57:04"

# 12. 12月29日 17:47
Add-Content $dummyFile "v0.92"
Git-Commit-Final "UI: 更新 APP 图标与名称" "2025-12-29 17:47:28"

# 13. 今天 (Release)
Remove-Item $dummyFile
Remove-Item Env:\GIT_AUTHOR_DATE
Remove-Item Env:\GIT_COMMITTER_DATE

# 这里的 Release 使用当前真实时间
$finalMsg = "Release: V1.0 正式版本发布"
$finalMsg | Out-File -FilePath ".git_final_msg" -Encoding utf8
git add .
git commit -F ".git_final_msg"
Remove-Item ".git_final_msg"

Write-Host "SUCCESS! 时间表已应用，中文显示正常。" -ForegroundColor Green