@echo off
rem Carga en la base de datos el catalogo de libros del scraper (datos\libros_arnoia.csv).
rem Sustituye el catalogo anterior. Tarda unos minutos; la web puede seguir encendida.
cd /d "%~dp0"
if not exist "datos\libros_arnoia.csv" (
  echo Falta el archivo datos\libros_arnoia.csv: copia aqui el CSV del scraper.
  pause
  exit /b 1
)
call mvnw.cmd -q spring-boot:run "-Dspring-boot.run.arguments=--catalogo.importar=datos/libros_arnoia.csv --spring.main.web-application-type=none --spring.datasource.hikari.data-source-properties.reWriteBatchedInserts=true"
pause
