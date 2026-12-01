$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$python = Join-Path $projectRoot '.venv-demo\Scripts\python.exe'
$sensorModel = Join-Path $projectRoot 'industrialguard_sensor_model.joblib'
$visionModel = Join-Path $projectRoot 'best.pt'
$sensorScript = Join-Path $PSScriptRoot 'ml\predict.py'
$visionScript = Join-Path $PSScriptRoot 'ml\predict_yolo.py'

foreach ($requiredPath in @($python, $sensorModel, $visionModel, $sensorScript, $visionScript)) {
    if (-not (Test-Path -LiteralPath $requiredPath -PathType Leaf)) {
        throw "Required local inference file is missing: $requiredPath"
    }
}

& $python -c 'import cv2, joblib, pandas, PIL, sklearn, torch, ultralytics'
if ($LASTEXITCODE -ne 0) {
    throw 'Install backend/ml/requirements.txt and the CPU PyTorch packages in .venv-demo before starting local inference.'
}

$env:ML_ENABLED = 'true'
$env:ML_PYTHON = $python
$env:ML_SCRIPT = $sensorScript
$env:ML_MODEL = $sensorModel
$env:ML_VISION_SCRIPT = $visionScript
$env:ML_VISION_MODEL = $visionModel

Set-Location -LiteralPath $PSScriptRoot
& mvn spring-boot:run
exit $LASTEXITCODE
