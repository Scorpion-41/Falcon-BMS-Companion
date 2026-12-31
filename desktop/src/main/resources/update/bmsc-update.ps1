# BMS Companion's update helper (PcUpdate.kt writes it out and starts it). It runs outside the program's folder while
# the program is closed, and leaves what happened in result.txt for the next start. ASCII only.
#
#   swap     waits for the program to close, puts the new one from <Dir>\.update\new in its place part by part (the old
#            parts wait in .update\old), starts it, and puts the old one back if anything fails or it does not start
#   restore  the same way back, for an update that was cut short
#   msi      runs Windows Installer on <Msi> into <Dir> and starts the program again
param(
    [Parameter(Mandatory = $true)][ValidateSet('swap', 'restore', 'msi')][string]$Mode,
    [Parameter(Mandatory = $true)][string]$Exe,
    [Parameter(Mandatory = $true)][string]$Work,
    [string]$From, [string]$To, [string]$Msi,
    [int]$LockSeconds = 20, [int]$StartSeconds = 120
)
$ErrorActionPreference = 'Stop'
$dir = [IO.Path]::GetDirectoryName($Exe)
$up = "$dir\.update"
$rescue = "$dir\Put the old version back.cmd"
$parts = @('app', 'runtime', [IO.Path]::GetFileName($Exe), 'portable.txt')
# In the folder only while the parts are being changed: should the PC stop in between, the program may not start.
$rescueText = @"
@echo off
rem BMS Companion's update was cut short. This puts the version before it back and starts it.
cd /d "%~dp0"
md ".update\undone" 2>nul
for %%F in ("$($parts -join '" "')") do if exist ".update\old\%%~F" (
  if exist "%%~F" move "%%~F" ".update\undone\" >nul
  move ".update\old\%%~F" "%%~F" >nul
)
start "" "$($parts[2])"
"@
$lock = [IO.File]::Open("$Work\helper.lock", 'Create', 'Write', 'None')

function Log($text) { [IO.File]::AppendAllText("$Work\update.log", "$([DateTime]::Now.ToString('s')) $text`r`n") }
function Result($state, $why) {
    [IO.File]::WriteAllText("$Work\result.txt", "$state`n$From`n$To`n$why")
    Log "result: $state $why"
}
function Test-Any($p) { [IO.File]::Exists($p) -or [IO.Directory]::Exists($p) }
function Get-Copies { @([Diagnostics.Process]::GetProcessesByName([IO.Path]::GetFileNameWithoutExtension($Exe)) | Where-Object { try { $_.MainModule.FileName -eq $Exe } catch { $false } }) }
function Wait-Closed($seconds) {
    for ($i = 0; $i -lt $seconds * 5; $i++) { if ((Get-Copies).Count -eq 0) { return $true }; Start-Sleep -Milliseconds 200 }
    return $false
}
# A rename on one drive: it happens whole or not at all. A file somebody holds open is waited for.
function Move-Part($from, $to) {
    $until = [DateTime]::Now.AddSeconds($LockSeconds)
    while ($true) {
        try {
            if ([IO.Directory]::Exists($from)) { [IO.Directory]::Move($from, $to) } else { [IO.File]::Move($from, $to) }
            return
        } catch {
            if ([DateTime]::Now -gt $until) { throw }
            Start-Sleep -Milliseconds 400
        }
    }
}
function Restore-Old {
    [void][IO.Directory]::CreateDirectory("$up\undone")
    foreach ($p in $parts) {
        if (-not (Test-Any "$up\old\$p")) { continue }
        if (Test-Any "$dir\$p") { Move-Part "$dir\$p" "$up\undone\$p" }
        Move-Part "$up\old\$p" "$dir\$p"
        Log "put back $p"
    }
}
function Start-Program {
    $si = New-Object Diagnostics.ProcessStartInfo $Exe
    $si.WorkingDirectory = $dir
    $si.UseShellExecute = $false
    [Diagnostics.Process]::Start($si)
}
function Clear-Staging {
    if ([IO.File]::Exists($rescue)) { [IO.File]::Delete($rescue) }
    for ($i = 0; $i -lt 10 -and [IO.Directory]::Exists($up); $i++) {
        try { [IO.Directory]::Delete($up, $true) } catch { Start-Sleep -Milliseconds 500 }
    }
}
# Did the new program start? It deletes "waiting" once it is up (PcUpdate.alive).
function Wait-Alive($process) {
    $until = [DateTime]::Now.AddSeconds($StartSeconds)
    while ([DateTime]::Now -lt $until) {
        if (-not [IO.File]::Exists("$Work\waiting")) { return $true }
        if ($process.HasExited) { Start-Sleep -Milliseconds 500; return -not [IO.File]::Exists("$Work\waiting") }
        Start-Sleep -Milliseconds 300
    }
    return $false
}

try {
    Log "$Mode $From -> $To in $dir"
    [IO.File]::WriteAllText("$Work\started", '')
    if ($Mode -eq 'msi') {
        $p = Start-Process msiexec.exe -ArgumentList "/i `"$Msi`" INSTALLDIR=`"$dir`" /passive /norestart" -Wait -PassThru
        if (@(0, 3010, 1641) -contains $p.ExitCode) { Result 'ok' '' } else { Result 'failed' "msi $($p.ExitCode)" }
        # Windows Installer closes the program only once it has permission: refused, it is still open and says so itself
        if ((Get-Copies).Count -eq 0 -and [IO.File]::Exists($Exe)) { [void](Start-Program) }
    }
    elseif (-not (Wait-Closed 60)) {
        Result 'failed' 'open'
        if ($Mode -eq 'swap') { Clear-Staging }
    }
    elseif ($Mode -eq 'restore') {
        Restore-Old
        Result 'failed' 'interrupted'
        [IO.File]::WriteAllText("$up\state", 'done')
        [void](Start-Program)
        Clear-Staging
    }
    else {
        $why = ''
        try {
            [IO.File]::WriteAllText("$up\state", 'swapping')
            [IO.File]::WriteAllText($rescue, $rescueText)
            foreach ($p in $parts) {
                $why = "locked $p"
                Move-Part "$dir\$p" "$up\old\$p"
                Move-Part "$up\new\$p" "$dir\$p"
                Log "swapped $p"
            }
            $why = 'start'
            Result 'ok' ''
            [IO.File]::WriteAllText("$Work\waiting", '')
            [IO.File]::WriteAllText("$up\state", 'done')
            $new = Start-Program
            if (-not (Wait-Alive $new)) {
                if (-not $new.HasExited) { & taskkill.exe /PID $new.Id /T /F | Out-Null }
                throw 'the new version did not start'
            }
            Log 'the new version is running'
        } catch {
            Log "failed: $($_.Exception.Message)"
            [IO.File]::WriteAllText("$up\state", 'swapping')
            [void](Wait-Closed 30)
            Restore-Old
            [IO.File]::Delete("$Work\waiting")
            Result 'failed' $why
            [IO.File]::WriteAllText("$up\state", 'done')
            [void](Start-Program)
        }
        Clear-Staging
    }
} catch {
    Log "stopped: $($_.Exception.Message)"
    Result 'failed' 'helper'
} finally {
    $lock.Close()
    foreach ($f in 'helper.lock', 'started', 'bmsc-update.ps1') { try { [IO.File]::Delete("$Work\$f") } catch { } }
}
