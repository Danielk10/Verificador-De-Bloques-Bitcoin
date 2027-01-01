# Compila minador_hibrido.cpp usando unicamente LLVM/Clang 23 (sin requerir Visual Studio ni Windows SDK)
param(
    [string]$LlvmBin = "C:\Program Files\LLVM\bin"
)

$ErrorActionPreference = "Stop"
$dir = Split-Path -Parent $MyInvocation.MyCommand.Path
$buildDir = Join-Path $dir "build"
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null

$clang = Join-Path $LlvmBin "clang++.exe"
$dlltool = Join-Path $LlvmBin "llvm-dlltool.exe"
$lldLink = Join-Path $LlvmBin "lld-link.exe"

@"
LIBRARY kernel32.dll
EXPORTS
ExitProcess
GetCommandLineA
GetSystemInfo
CreateThread
SetThreadPriority
WaitForSingleObject
WaitForMultipleObjects
CloseHandle
Sleep
QueryPerformanceCounter
QueryPerformanceFrequency
"@ | Set-Content -Encoding Ascii (Join-Path $buildDir "kernel32.def")

@"
LIBRARY msvcrt.dll
EXPORTS
printf
puts
putchar
fflush
malloc
free
memcpy
memset
strcmp
atoi
"@ | Set-Content -Encoding Ascii (Join-Path $buildDir "msvcrt.def")

@"
LIBRARY OpenCL.dll
EXPORTS
clGetPlatformIDs
clGetDeviceIDs
clGetDeviceInfo
clCreateContext
clCreateCommandQueueWithProperties
clCreateProgramWithSource
clBuildProgram
clGetProgramBuildInfo
clCreateKernel
clCreateBuffer
clSetKernelArg
clEnqueueWriteBuffer
clEnqueueNDRangeKernel
clEnqueueReadBuffer
clReleaseMemObject
clReleaseKernel
clReleaseProgram
clReleaseCommandQueue
clReleaseContext
"@ | Set-Content -Encoding Ascii (Join-Path $buildDir "opencl.def")

& $dlltool -m i386:x86-64 -d (Join-Path $buildDir "kernel32.def") -l (Join-Path $buildDir "kernel32.lib")
& $dlltool -m i386:x86-64 -d (Join-Path $buildDir "msvcrt.def")   -l (Join-Path $buildDir "msvcrt.lib")
& $dlltool -m i386:x86-64 -d (Join-Path $buildDir "opencl.def")   -l (Join-Path $buildDir "opencl.lib")

$obj = Join-Path $buildDir "minador_hibrido.obj"
$exe = Join-Path $buildDir "minador_hibrido.exe"

& $clang -std=c++20 -O3 -mavx2 -march=native -fno-exceptions -fno-rtti -fno-stack-protector -mno-stack-arg-probe -c (Join-Path $dir "minador_hibrido.cpp") -o $obj
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $lldLink /subsystem:console /entry:mainCRTStartup /out:$exe $obj (Join-Path $buildDir "kernel32.lib") (Join-Path $buildDir "msvcrt.lib") (Join-Path $buildDir "opencl.lib")
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Compilado exitosamente: $exe"
