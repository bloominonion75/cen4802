$ErrorActionPreference = "Stop"

# Project and deployment locations
$projectDir = $PSScriptRoot
$deployDir = Join-Path $projectDir "deployment"
$jarName = "task-manager-1.0.jar"
$builtJar = Join-Path $projectDir "target\$jarName"
$deployJar = Join-Path $deployDir $jarName
$port = 8081

try {
	Write-Host "____ TASK MANAGER DEPLOYMENT ____" -ForegroundColor Cyan

	# STEP 1: Build the application
	Write-Host "'n[1/5] Building application..."

	Push-Location $projectDir
	mvn clean package

	if ($LASTEXITCODE -ne 0) {
		throw "Maven build failed :("
	}

	Pop-Location

	if (!(Test-Path $builtJar)) {
		throw "Build artifact was not found :("
	}

	Write-Host "BUILD SUCCESS!" -ForegroundColor Green

	# STEP 2: Prepare deployment folder
	Write-Host "`n[2/5] Preparing deployment folder..."

    	New-Item -ItemType Directory -Force -Path $deployDir | Out-Null

    	# STEP 3: Stop the previous deployed version
    	Write-Host "`n[3/5] Checking for previous deployment..."

    		$listeners = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue

    	foreach ($listener in $listeners) {
        $oldProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $($listener.OwningProcess)"

        if ($oldProcess.CommandLine -notlike "*$jarName*") {
        	    throw "Port $port is occupied by another application. Deployment stopped."
        }

        Stop-Process -Id $listener.OwningProcess -Force
        Write-Host "Previous Task Manager stopped."
    }

    	# STEP 4: Copy and launch the new application
    	Write-Host "`n[4/5] Copying and starting new version..."

    	Copy-Item $builtJar $deployJar -Force

    	$stdout = Join-Path $deployDir "application.log"
    	$stderr = Join-Path $deployDir "error.log"

    	$app = Start-Process -FilePath "java" `
        	-ArgumentList "-jar `"$deployJar`"" `
        	-WorkingDirectory $deployDir `
        	-RedirectStandardOutput $stdout `
        	-RedirectStandardError $stderr `
        	-PassThru

    	# STEP 5: Verify application response
    	Write-Host "`n[5/5] Checking application response..."

    	$ready = $false

    	for ($i = 1; $i -le 20; $i++) {
        	Start-Sleep -Seconds 1

        if ($app.HasExited) {
            	throw "Application stopped unexpectedly. Check error.log."
        }

        try {
            $response = Invoke-WebRequest `
                -Uri "http://localhost:$port" `
                -UseBasicParsing `
                -TimeoutSec 2

            if ($response.StatusCode -eq 200) {
                $ready = $true
                break
            }
        }
        catch {
            # Application may still be starting
        }
    }

    if (!$ready) {
        Stop-Process -Id $app.Id -Force -ErrorAction SilentlyContinue
        throw "Deployment verification failed. Application did not respond."
    }

    Write-Host "`n_______________________________"
    Write-Host "DEPLOYMENT SUCCESSFUL!" -ForegroundColor Green
    Write-Host "Application: Task Manager"
    Write-Host "Port: $port"
    Write-Host "Process ID: $($app.Id)"
    Write-Host "URL: http://localhost:$port"
    Write-Host "__________________________________"

}
catch {
    Write-Host "`nWORKFLOW FAILED: $_" -ForegroundColor Red
    exit 1
}