Write-Host "Starting Threat Intelligence Platform Services..." -ForegroundColor Cyan

$projectPath = "C:\Users\Mubashar Saeed\Downloads\threat-intel-platform\threat-intel-platform"

# Start Database Service
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$projectPath\database-service'; Write-Host 'Database Service Starting...' -ForegroundColor Green; mvn spring-boot:run"

Start-Sleep -Seconds 5

# Start Ranking Service
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$projectPath\ranking-service'; Write-Host 'Ranking Service Starting...' -ForegroundColor Green; mvn spring-boot:run"

# Start Extraction Service  
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$projectPath\extraction-service'; Write-Host 'Extraction Service Starting...' -ForegroundColor Green; mvn spring-boot:run"

# Start Ingestion Service
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$projectPath\ingestion-service'; Write-Host 'Ingestion Service Starting...' -ForegroundColor Green; mvn spring-boot:run"

Write-Host "Services starting! Wait 30 seconds then refresh browser." -ForegroundColor Yellow
