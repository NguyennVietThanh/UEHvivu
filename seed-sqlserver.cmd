@echo off
setlocal
cd /d "%~dp0"
set "UEH_SQLCMD=C:\Program Files\Microsoft SQL Server\Client SDK\ODBC\170\Tools\Binn\SQLCMD.EXE"
if not exist "%UEH_SQLCMD%" (
  echo SQLCMD not found. Open database\seed-10-per-table.sql in SSMS and execute on THANH.
  exit /b 1
)
echo Add 10 linked sample records to UEHvivu on THANH. Existing data is preserved.
echo Enter the SQL Server sa password at the prompt. It will not be stored.
"%UEH_SQLCMD%" -S "tcp:THANH,1433" -U sa -N -C -l 10 -b -f 65001 -i "database\seed-10-per-table.sql"
if errorlevel 1 (
  echo Seed failed. Review the SQL error above. No partial seed transaction is committed.
  exit /b 1
)
echo Seed complete. Refresh UEHvivu tables in SSMS.
