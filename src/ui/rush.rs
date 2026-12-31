//! When Settings opens, the app icon rushes out of the screen at you, once.

use eframe::egui::{self, Color32, Rect, pos2, vec2};

use crate::theme;

/// How long the rush lasts, in seconds.
const SECS: f64 = 0.85;

/// Call every frame with whether Settings is open; it flies on the frame that turns true.
pub(super) fn paint(ctx: &egui::Context, open: bool, icon: &crate::appicon::Variant, accent: Color32) {
    let id = egui::Id::unique("settings-icon-rush");
    let now = ctx.input(|i| i.time);
    // The first frame only notes how things are: starting on Settings isn't opening it.
    let (was, mut start) = ctx.data(|d| d.get_temp::<(bool, Option<f64>)>(id)).unwrap_or((open, None));
    if open && !was && !theme::anim_off() {
        start = Some(now);
    }
    if !open || start.is_some_and(|t| now - t >= SECS) {
        start = None;
    }
    ctx.data_mut(|d| d.insert_temp(id, (open, start)));
    let Some(start) = start else { return };
    let k = ((now - start) / SECS).clamp(0.0, 1.0) as f32;
    let screen = ctx.content_rect();
    // Slow off the mark, then past you.
    let size = 56.0 + (screen.width().max(screen.height()) * 0.95 - 56.0) * k * k;
    let alpha = (k / 0.12).min(1.0) * (1.0 - ((k - 0.6) / 0.4).clamp(0.0, 1.0));
    let painter = ctx.layer_painter(egui::LayerId::new(egui::Order::Tooltip, id));
    let at = screen.center();
    painter.add(super::karaoke::aura_mesh(Rect::from_center_size(at, vec2(size, size) * 2.0), theme::with_alpha(accent, 0.55 * alpha)));
    // Two echoes trail behind it, smaller and fainter.
    for (scale, seen) in [(0.55, 0.18), (0.76, 0.35), (1.0, 1.0)] {
        if let Some(tex) = super::pages::icon_texture(ctx, icon, size.min(512.0)) {
            let r = Rect::from_center_size(at, vec2(size, size) * scale);
            painter.image(tex.id(), r, Rect::from_min_max(pos2(0.0, 0.0), pos2(1.0, 1.0)), Color32::WHITE.gamma_multiply(alpha * seen));
        }
    }
    ctx.request_repaint();
}
