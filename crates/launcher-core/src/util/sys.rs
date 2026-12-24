//! Host information: OS, architecture, physical memory.

use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "lowercase")]
pub enum Os {
    Windows,
    Macos,
    Linux,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "lowercase")]
pub enum Arch {
    X86,
    X64,
    Arm64,
    Arm,
}

pub fn current_os() -> Os {
    if cfg!(windows) {
        Os::Windows
    } else if cfg!(target_os = "macos") {
        Os::Macos
    } else {
        Os::Linux
    }
}

pub fn current_arch() -> Arch {
    match std::env::consts::ARCH {
        "x86" => Arch::X86,
        "aarch64" => Arch::Arm64,
        "arm" => Arch::Arm,
        _ => Arch::X64,
    }
}

/// Logical processor cores (1 when unknown).
pub fn cpu_cores() -> usize {
    std::thread::available_parallelism().map_or(1, usize::from)
}

/// Memory that programs can still take without swapping, in MiB (0 when unknown).
pub fn available_memory_mb() -> u64 {
    sysinfo::System::new().ok().map_or(0, |mut sys| {
        sys.refresh_memory();
        sys.available_memory() / (1024 * 1024)
    })
}

/// Total physical memory in MiB (falls back to 8 GiB if it cannot be determined).
pub fn total_memory_mb() -> u64 {
    let total = sysinfo::System::new().ok().map_or(0, |mut sys| {
        sys.refresh_memory();
        sys.total_memory()
    });
    match total {
        0 => 8192,
        bytes => bytes / (1024 * 1024),
    }
}

/// What the computer is, shown at the bottom of Settings and copied into bug reports.
#[derive(Debug, Clone, Serialize)]
#[cfg_attr(feature = "specta", derive(specta::Type))]
#[serde(rename_all = "camelCase")]
pub struct ComputerInfo {
    /// The system with its version, e.g. "Linux (Ubuntu 24.04)" or "Windows 11 Home".
    pub system: String,
    /// The processor's name ("" when unknown).
    pub cpu: String,
    /// Logical cores.
    pub cores: u32,
    /// Physical memory in MiB.
    pub memory_mb: u32,
    /// The graphics card, when its driver tells (NVIDIA or AMD).
    pub gpu: Option<String>,
}

/// Reads the computer summary. The graphics card asks `nvidia-smi`, which can take up to 2 s.
pub async fn computer_info() -> ComputerInfo {
    let cpu = sysinfo::System::new().ok().and_then(|mut sys| {
        sys.refresh_cpu_list(sysinfo::CpuRefreshKind::nothing());
        sys.cpus().first().map(|c| c.brand().trim().to_owned())
    });
    ComputerInfo {
        system: sysinfo::System::long_os_version()
            .or_else(|_| sysinfo::System::name())
            .unwrap_or_else(|_| format!("{:?}", current_os())),
        cpu: cpu.unwrap_or_default(),
        cores: cpu_cores() as u32,
        memory_mb: total_memory_mb() as u32,
        gpu: crate::perf::gpu().await.map(|g| g.name),
    }
}
