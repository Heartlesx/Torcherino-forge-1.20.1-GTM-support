$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$bin = Join-Path $env:JAVA_HOME 'bin'
$cp = '../libs/*'
New-Item -ItemType Directory -Path '../out' -Force | Out-Null
function Compile($dir, $classpath) {
    $files = Get-ChildItem $dir -Recurse -Filter *.java
    & "$bin\javac.exe" --release 8 -encoding UTF-8 -cp $classpath -d "build/$dir" $files.FullName
    if ($LASTEXITCODE) { throw "compile failed: $dir" }
}
foreach ($dir in 'build/src','build/stub','build/test') {
    if (Test-Path $dir) { Get-ChildItem $dir -Recurse -File -Filter *.class | Remove-Item }
}
Compile stub $cp
Compile src "build/stub;$cp"
$name = 'Torcherino-1.12.2-8.0.0-directed-GT特供.jar'
$jar = "build/$name"
& "$bin\jar.exe" cf $jar -C build/src . -C resources .
if ($LASTEXITCODE) { throw 'packaging failed' }
Compile test "build/stub;$jar;$cp"
foreach ($test in 'HookTest','RangeValuesTest','LegacySaveTest','DirectedTest') {
    & "$bin\java.exe" -cp "build/stub;$jar;build/test;$cp" $test
    if ($LASTEXITCODE) { throw "$test failed" }
}
& python verify.py $jar
if ($LASTEXITCODE) { throw 'alignment failed' }
Move-Item -LiteralPath $jar -Destination "../out/$name" -Force
Write-Host "BUILD OK: $name"
