//! White fireflies drifting about, each with a soft glow: behind and in front of the
//! lyrics' glass pane, and in Settings.

use eframe::egui::{self, Color32, Pos2, Rect, pos2};

use crate::theme;

/// A number from 0 to 1 that stays the same for firefly `i`'s trait `k`.
fn noise(i: u32, k: u32) -> f32 {
    let mut x = i.wrapping_mul(0x9e37_79b9) ^ k.wrapping_mul(0x85eb_ca6b) ^ 0x2545_f491;
    x ^= x >> 16;
    x = x.wrapping_mul(0x7feb_352d);
    x ^= x >> 15;
    (x % 10_000) as f32 / 10_000.0
}

/// Where firefly `i` is at `t` seconds, as fractions of the area: a slow drift in one
/// direction, wrapping round, with two wobbles of its own on top.
fn place(i: u32, t: f32) -> (f32, f32) {
    let drift = |k: u32, speed: f32| (noise(i, k) + t * (noise(i, k + 1) - 0.5) * speed).rem_euclid(1.0);
    let wobble = |k: u32, size: f32| (t * (0.3 + noise(i, k)) + noise(i, k + 1) * std::f32::consts::TAU).sin() * size;
    (drift(1, 0.045) + wobble(5, 0.035) + wobble(7, 0.012), drift(3, 0.035) + wobble(9, 0.045) + wobble(11, 0.016))
}

/// A round light: `color` in the middle, fading to nothing at `radius`.
fn glow(at: Pos2, radius: f32, color: Color32) -> egui::Shape {
    const SIDES: u32 = 24;
    let mut mesh = egui::Mesh::default();
    mesh.colored_vertex(at, color);
    for n in 0..SIDES {
        let angle = n as f32 / SIDES as f32 * std::f32::consts::TAU;
        mesh.colored_vertex(at + egui::Vec2::angled(angle) * radius, Color32::TRANSPARENT);
        mesh.add_triangle(0, 1 + n, 1 + (n + 1) % SIDES);
    }
    egui::Shape::mesh(mesh)
}

/// `count` fireflies over `area`, `alpha` seen. `key` names the swarm: each time it comes
/// back after being away, it flies out from the middle again.
pub(super) fn paint(painter: &egui::Painter, area: Rect, key: &str, count: u32, alpha: f32) {
    let ctx = painter.ctx().clone();
    // With animations off there's nothing to fly.
    if alpha <= 0.01 || theme::anim_off() || area.width() < 1.0 || area.height() < 1.0 {
        return;
    }
    let now = ctx.input(|i| i.time);
    let id = egui::Id::unique(("fireflies", key));
    let pass = ctx.cumulative_pass_nr();
    let (born, last) = ctx.data(|d| d.get_temp::<(f64, u64)>(id)).unwrap_or((now, pass));
    let born = if pass.saturating_sub(last) > 2 { now } else { born };
    ctx.data_mut(|d| d.insert_temp(id, (born, pass)));
    let out = theme::ease_out(((now - born) / 1.4) as f32);
    let t = now as f32;
    let seed = key.bytes().fold(0u32, |h, b| h.wrapping_mul(31).wrapping_add(u32::from(b)));
    // On a light surface the white centres need a warmer halo to be seen.
    let halo = if theme::light() { theme::song_colours().map_or(Color32::from_rgb(235, 170, 40), |p| theme::deepen(p[0], theme::bg(), 2.0)) } else { Color32::WHITE };
    for n in 0..count {
        let i = seed.wrapping_add(n);
        let (x, y) = place(i, t);
        let target = pos2(area.left() + area.width() * x, area.top() + area.height() * y);
        let at: Pos2 = area.center() + (target - area.center()) * (0.35 + 0.65 * out);
        // Each glows and dims at its own pace.
        let blink = 0.55 + 0.45 * (t * (0.8 + noise(i, 13) * 1.7) + noise(i, 14) * std::f32::consts::TAU).sin();
        let a = alpha * out * (0.25 + 0.75 * blink);
        let r = 1.5 + noise(i, 15) * 1.8;
        painter.add(glow(at, r * 7.5, theme::with_alpha(halo, 0.30 * a)));
        painter.add(glow(at, r * 3.0, theme::with_alpha(halo, 0.45 * a)));
        painter.circle_filled(at, r, theme::with_alpha(Color32::WHITE, a));
    }
    if ctx.input(|i| i.focused) {
        super::pace::repaint_after(&ctx, std::time::Duration::from_millis(16));
    }
}
