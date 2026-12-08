@echo off
rem ---------------------------------------------------------------------------
rem  HireAI e-mail settings (optional)
rem  1. Copy this file and rename the copy to  mail-settings.bat
rem  2. Fill in your details below and save.
rem  3. Start HireAI with start-hireai.bat - it loads this file automatically.
rem
rem  Gmail: turn on 2-Step Verification, then create an App Password at
rem  https://myaccount.google.com/apppasswords and paste the 16 characters below.
rem  Without this file HireAI still works and shows notifications in the app only.
rem ---------------------------------------------------------------------------
set "SPRING_MAIL_HOST=smtp.gmail.com"
set "SPRING_MAIL_PORT=587"
set "SPRING_MAIL_USERNAME=your.address@gmail.com"
set "SPRING_MAIL_PASSWORD=your16characterapppassword"
set "MAIL_FROM=HireAI <your.address@gmail.com>"
rem Address people open HireAI at (used for links in e-mails)
set "APP_URL=http://localhost:5173"
rem Time zone used to write interview times in e-mails
set "APP_TIME_ZONE=Asia/Kolkata"
