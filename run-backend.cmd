@echo off
rem 后端启动脚本：先加载 .env 环境变量，再运行 Spring Boot（供 Start-Process 脱离会话启动使用）
cd /d D:\opencode_data\20261215-TalkWise
for /f "usebackq eol=# tokens=1,* delims==" %%a in (`findstr /r /v "^$" .env`) do set "%%a=%%b"
call mvn spring-boot:run > logs\backend-stdout.log 2> logs\backend-stderr.log
