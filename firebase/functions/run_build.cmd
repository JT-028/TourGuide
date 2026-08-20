@echo off
REM Build TypeScript Cloud Functions
npm run build
exit /b %ERRORLEVEL%