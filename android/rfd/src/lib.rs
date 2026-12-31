//! Stands in for `rfd` on Android until a real system picker is written:
//! every dialog answers as if it was cancelled.

use std::path::{Path, PathBuf};

#[derive(Default)]
pub struct FileDialog;

impl FileDialog {
    pub fn new() -> Self {
        Self
    }
    pub fn set_title(self, _: impl Into<String>) -> Self {
        self
    }
    pub fn set_directory(self, _: impl AsRef<Path>) -> Self {
        self
    }
    pub fn set_file_name(self, _: impl Into<String>) -> Self {
        self
    }
    pub fn add_filter<T: ToString>(self, _: impl Into<String>, _: &[T]) -> Self {
        self
    }
    pub fn pick_folder(self) -> Option<PathBuf> {
        None
    }
    pub fn pick_file(self) -> Option<PathBuf> {
        None
    }
    pub fn pick_files(self) -> Option<Vec<PathBuf>> {
        None
    }
    pub fn save_file(self) -> Option<PathBuf> {
        None
    }
}

pub enum MessageLevel {
    Error,
}

pub enum MessageButtons {
    Ok,
}

#[derive(Default)]
pub struct MessageDialog;

impl MessageDialog {
    pub fn new() -> Self {
        Self
    }
    pub fn set_level(self, _: MessageLevel) -> Self {
        self
    }
    pub fn set_title(self, _: impl Into<String>) -> Self {
        self
    }
    pub fn set_description(self, _: impl Into<String>) -> Self {
        self
    }
    pub fn set_buttons(self, _: MessageButtons) -> Self {
        self
    }
    pub fn show(self) {}
}
