@echo off
set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.12"
cd /d D:\Local-Service-App\backend
call mvnw.cmd spring-boot:run > run.log 2>&1
