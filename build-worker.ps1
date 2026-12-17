$ErrorActionPreference = "Stop"

$ProjectDir = $PSScriptRoot
$JdkBin = "C:\Program Files\Java\jdk-17.0.1\bin"
$Javac = Join-Path $JdkBin "javac.exe"
$JarTool = Join-Path $JdkBin "jar.exe"

$McRoot = "D:\mc\PCL全版本\.minecraft"
$McInstance = Join-Path $McRoot "versions\1.20.4-Fabric_0.17.2 拍摄建筑服务器"
$McIntermediary = Join-Path $McInstance ".fabric\remappedJars\minecraft-1.20.4-0.17.2\client-intermediary.jar"
$LibRoot = Join-Path $McRoot "libraries"

$CompileJars = @(
    $McIntermediary,
    (Join-Path $LibRoot "com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"),
    (Join-Path $LibRoot "com\google\guava\guava\32.1.2-jre\guava-32.1.2-jre.jar"),
    (Join-Path $LibRoot "com\mojang\authlib\6.0.52\authlib-6.0.52.jar"),
    (Join-Path $LibRoot "com\mojang\brigadier\1.2.9\brigadier-1.2.9.jar"),
    (Join-Path $LibRoot "com\mojang\datafixerupper\6.0.8\datafixerupper-6.0.8.jar"),
    (Join-Path $LibRoot "it\unimi\dsi\fastutil\8.5.12\fastutil-8.5.12.jar"),
    (Join-Path $LibRoot "org\slf4j\slf4j-api\2.0.7\slf4j-api-2.0.7.jar"),
    (Join-Path $LibRoot "org\joml\joml\1.10.5\joml-1.10.5.jar"),
    (Join-Path $LibRoot "io\netty\netty-buffer\4.1.97.Final\netty-buffer-4.1.97.Final.jar"),
    (Join-Path $LibRoot "io\netty\netty-common\4.1.97.Final\netty-common-4.1.97.Final.jar")
)

$WorkerClasses = Join-Path $ProjectDir "build\worker-classes"
$LibsOut = Join-Path $ProjectDir "build\libs"
$OutWorkerJar = Join-Path $LibsOut "mc-quick-world-worker.jar"
$Sources = Get-ChildItem -Path (Join-Path $ProjectDir "src\worker\java") -Recurse -Filter "*.java"

$LatestSrc = ($Sources | Sort-Object LastWriteTimeUtc -Descending | Select-Object -First 1).LastWriteTimeUtc
if ((Test-Path -LiteralPath $OutWorkerJar) -and ((Get-Item -LiteralPath $OutWorkerJar).LastWriteTimeUtc -ge $LatestSrc)) {
    Write-Host "[mc-quick-world] Worker JAR up to date: $OutWorkerJar"
    exit 0
}

if (Test-Path -LiteralPath $WorkerClasses) { Remove-Item -LiteralPath $WorkerClasses -Recurse -Force }
New-Item -ItemType Directory -Path $WorkerClasses -Force | Out-Null
New-Item -ItemType Directory -Path $LibsOut -Force | Out-Null

$Classpath = ($CompileJars | Where-Object { $_ -and (Test-Path -LiteralPath $_) }) -join ";"
$SourcePaths = $Sources | Select-Object -ExpandProperty FullName

Write-Host "[mc-quick-world] Compiling $($SourcePaths.Count) worker Java files..."
& $Javac --release 17 -encoding UTF-8 -proc:none -Xlint:unchecked -cp $Classpath -d $WorkerClasses $SourcePaths
if ($LASTEXITCODE -ne 0) {
    throw "Worker compilation failed with exit code $LASTEXITCODE"
}

& $JarTool cf $OutWorkerJar -C $WorkerClasses .
if ($LASTEXITCODE -ne 0) {
    throw "Worker JAR packaging failed"
}
Write-Host "[mc-quick-world] Built worker JAR: $OutWorkerJar"
