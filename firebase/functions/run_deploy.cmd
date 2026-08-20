@echo off
REM Deploy Cloud Functions using firebase-tools
npx firebase-tools deploy --only functions
exit /b %ERRORLEVEL%