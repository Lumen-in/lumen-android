//! The opening animation. The tails streak in and the blade lands with white fireflies
//! flying beside them; the mark fades, the fireflies go round and round, gather into
//! "67", a dot joins them to make it "6.7", and it all scatters into the app.
//! A click or a key press skips to the end.

use std::f32::consts::{PI, TAU};

use crate::theme;
use eframe::egui::{self, Color32, Pos2, Rect, TextureHandle, TextureOptions, Vec2, pos2, vec2};

use super::aurora::Lights;

/// When the mark starts to leave, and how long it takes.
const LOGO_OUT: f32 = 1.75;
const LOGO_FADE: f32 = 0.55;
/// The fireflies leave the mark for the circle.
const ORBIT: f32 = 1.55;
/// They leave the circle for the digits.
const DIGITS: f32 = 3.15;
/// The dot arrives.
const DOT: f32 = 4.15;
/// It all scatters.
const OUT: f32 = 5.35;
const SECS: f32 = 6.0;

/// Fireflies in each digit, and in the dot.
const PER_DIGIT: usize = 62;
const IN_DOT: usize = 16;
const FLIES: usize = 2 * PER_DIGIT + IN_DOT;

fn texture(ctx: &egui::Context, key: &str, png: &[u8]) -> Option<TextureHandle> {
    let id = egui::Id::unique(("splash", key));
    if let Some(t) = ctx.data(|d| d.get_temp::<TextureHandle>(id)) {
        return Some(t);
    }
    let img = image::load_from_memory(png).ok()?.to_rgba8();
    let size = [img.width() as usize, img.height() as usize];
    let t = ctx.load_texture(key, egui::ColorImage::from_rgba_unmultiplied(size, img.as_raw()), TextureOptions::LINEAR);
    ctx.data_mut(|d| d.insert_temp(id, t.clone()));
    Some(t)
}

/// A number from 0 to 1 that stays the same for firefly `i`'s trait `k`.
fn noise(i: usize, k: u32) -> f32 {
    let mut x = (i as u32).wrapping_mul(0x9e37_79b9) ^ k.wrapping_mul(0x85eb_ca6b) ^ 0x2545_f491;
    x ^= x >> 16;
    x = x.wrapping_mul(0x7feb_352d);
    x ^= x >> 15;
    (x % 10_000) as f32 / 10_000.0
}

fn smooth(x: f32) -> f32 {
    let x = x.clamp(0.0, 1.0);
    x * x * x * (x * (x * 6.0 - 15.0) + 10.0)
}

fn out_quart(x: f32) -> f32 {
    1.0 - (1.0 - x.clamp(0.0, 1.0)).powi(4)
}

/// Points along the strokes of a digit, evenly spaced, in a box 1 tall and 0.62 wide
/// centred on the origin.
fn digit(strokes: &[Vec<Vec2>], count: usize) -> Vec<Vec2> {
    let segments: Vec<(Vec2, Vec2)> = strokes.iter().flat_map(|s| s.windows(2).map(|w| (w[0], w[1]))).collect();
    let total: f32 = segments.iter().map(|(a, b)| (*b - *a).length()).sum();
    (0..count)
        .map(|n| {
            let mut left = total * (n as f32 + 0.5) / count as f32;
            for (a, b) in &segments {
                let len = (*b - *a).length();
                if left <= len {
                    return *a + (*b - *a) * (left / len.max(1e-6));
                }
                left -= len;
            }
            segments.last().map_or(Vec2::ZERO, |s| s.1)
        })
        .collect()
}

/// An elliptical arc from angle `from` to `to` (0 is right, angles go clockwise).
fn arc(c: Vec2, rx: f32, ry: f32, from: f32, to: f32) -> Vec<Vec2> {
    (0..=28).map(|i| { let a = egui::lerp(from..=to, i as f32 / 28.0); c + vec2(rx * a.cos(), ry * a.sin()) }).collect()
}

fn six() -> Vec<Vec2> {
    // The bowl, and the back sweeping up from its left side and over to the right.
    let bowl = arc(vec2(0.0, 0.21), 0.28, 0.29, PI, PI + TAU);
    let back = arc(vec2(0.03, 0.21), 0.31, 0.71, PI, PI * 1.62);
    digit(&[back, bowl], PER_DIGIT)
}

fn seven() -> Vec<Vec2> {
    let top = vec![vec2(-0.29, -0.49), vec2(0.30, -0.49)];
    let leg = vec![vec2(0.30, -0.49), vec2(0.14, -0.14), vec2(0.0, 0.20), vec2(-0.08, 0.50)];
    digit(&[top, leg], PER_DIGIT)
}

pub(super) fn show(ctx: &egui::Context) {
    let done = egui::Id::unique("splash-done");
    if theme::anim_off() || ctx.data(|d| d.get_temp::<bool>(done)).unwrap_or(false) {
        return;
    }
    // Its own clock, a frame at a time, so a slow first frame doesn't skip it.
    let clock = egui::Id::unique("splash-clock");
    let mut t = ctx.data(|d| d.get_temp::<f32>(clock)).unwrap_or(0.0);
    let step = ctx.input(|i| i.stable_dt).min(1.0 / 30.0);
    let skip = ctx.input(|i| i.pointer.any_click() || i.events.iter().any(|e| matches!(e, egui::Event::Key { pressed: true, .. })));
    if skip && t > 0.2 {
        t = t.max(OUT);
    }
    ctx.data_mut(|d| d.insert_temp(clock, t + step));
    let finished = t >= SECS;
    if finished {
        ctx.data_mut(|d| {
            d.insert_temp(done, true);
            d.remove::<TextureHandle>(egui::Id::unique(("splash", "tails")));
            d.remove::<TextureHandle>(egui::Id::unique(("splash", "blade")));
        });
        return;
    }
    let (Some(tails), Some(blade)) = (
        texture(ctx, "tails", include_bytes!("../../assets/icon/splash-tails.png")),
        texture(ctx, "blade", include_bytes!("../../assets/icon/splash-blade.png")),
    ) else {
        return;
    };
    let ease = |from: f32, len: f32| out_quart((t - from) / len);
    let leave = 1.0 - smooth((t - OUT) / (SECS - OUT));
    let logo = 1.0 - smooth((t - LOGO_OUT) / LOGO_FADE);
    let screen = ctx.content_rect();
    egui::Area::new(egui::Id::unique("splash")).order(egui::Order::Tooltip).fixed_pos(screen.min).show(ctx, |ui| {
        ui.set_clip_rect(screen);
        // Nothing under it takes clicks while it's up.
        ui.allocate_rect(screen, egui::Sense::click_and_drag());
        let p = ui.painter();
        p.rect_filled(screen, 0.0, Color32::from_black_alpha((255.0 * leave) as u8));
        let side = (screen.height() * 0.42).min(screen.width() * 0.5).min(340.0);
        let c = screen.center() - vec2(0.0, side * 0.12);
        // The glow swells behind the mark.
        let glow = ease(0.25, 0.9) * logo;
        for i in 0..28 {
            let f = i as f32 / 28.0;
            p.circle_filled(c, side * (0.85 - 0.7 * f) * (0.7 + 0.3 * ease(0.25, 1.4)), Color32::from_rgba_unmultiplied(200, 0, 30, (4.0 * glow) as u8));
        }
        // Shockwaves as the blade lands.
        for delay in [0.62, 0.8] {
            let w = ((t - delay) / 0.8).clamp(0.0, 1.0);
            if w > 0.0 && w < 1.0 {
                p.circle_stroke(c, side * (0.3 + w * 0.9), egui::Stroke::new(2.5 * (1.0 - w), theme::with_alpha(Color32::from_rgb(255, 50, 60), (1.0 - w) * 0.7 * logo)));
            }
        }
        if logo > 0.0 {
            let uv = Rect::from_min_max(pos2(0.0, 0.0), pos2(1.0, 1.0));
            let art = |center: Pos2, scale: f32| Rect::from_center_size(center, vec2(side, side) * scale);
            let a = ease(0.0, 0.7);
            let flutter = (t * 9.0).sin() * side * 0.008 * a;
            p.image(tails.id(), art(c - vec2((1.0 - a) * screen.width() * 0.6, -flutter), 1.0), uv, Color32::WHITE.gamma_multiply(a * logo));
            let b = ease(0.3, 0.55);
            let pop = 1.0 + (1.0 - logo) * 0.35 + ((t - 0.75).clamp(0.0, 0.35) / 0.35 * PI).sin() * 0.06;
            p.image(blade.id(), art(c - vec2((1.0 - b) * screen.width() * 0.45, 0.0), pop), uv, Color32::WHITE.gamma_multiply(b * logo));
            // The name, letter by letter.
            for (i, ch) in "LUMEN".chars().enumerate() {
                let k = ease(0.85 + i as f32 * 0.09, 0.45);
                let at = pos2(c.x + (i as f32 - 2.0) * side * 0.17, c.y + side * 0.66 + (1.0 - k) * 24.0);
                p.text(at, egui::Align2::CENTER_CENTER, ch, theme::bold(side * 0.13), Color32::WHITE.gamma_multiply(k * logo));
            }
        }
        fireflies(p, screen, c, side, t, leave);
    });
    ctx.request_repaint();
}

/// Where firefly `i` is at `t`: beside the mark, then round the circle, then in its digit.
fn place(i: usize, t: f32, screen: Rect, c: Pos2, side: f32, shapes: &(Vec<Vec2>, Vec<Vec2>)) -> Pos2 {
    let height = (screen.height() * 0.36).min(screen.width() * 0.34).min(300.0);
    // Room between the digits opens as the dot comes.
    let gap = egui::lerp(0.40..=0.52, smooth((t - DOT) / 0.45));
    let centre = screen.center();

    // Flying in beside the mark, each a little behind it.
    let lag = noise(i, 1) * 0.45;
    let arrive = out_quart((t - lag * 0.6) / (0.75 + 0.3 * noise(i, 2)));
    let around = noise(i, 3) * TAU + t * (0.5 + noise(i, 4)) * if i % 2 == 0 { 1.0 } else { -1.0 };
    let reach = side * (0.36 + 0.34 * noise(i, 5));
    let beside = c + vec2(around.cos() * reach * 1.15, around.sin() * reach * 0.85)
        - vec2((1.0 - arrive) * screen.width() * (0.62 + 0.3 * noise(i, 6)), (t * 3.0 + noise(i, 7) * TAU).sin() * side * 0.05 * (1.0 - arrive));

    // Round and round: an even ring of them, a little thick, going faster then easing.
    let spun = (t - ORBIT).max(0.0);
    let angle = i as f32 / FLIES as f32 * TAU * 5.0 + noise(i, 8) * 0.5 + spun * 2.4 + spun * spun * 0.55;
    let radius = height * (0.70 + 0.11 * (noise(i, 9) - 0.5) * 2.0 + 0.04 * (t * 4.0 + noise(i, 10) * TAU).sin());
    let ring = centre + Vec2::angled(angle) * radius;
    let to_ring = smooth((t - ORBIT - noise(i, 11) * 0.35) / 0.8);
    let mut at = beside + (ring - beside) * to_ring;

    // Into the digits, or the dot.
    let (target, start, long) = if i < 2 * PER_DIGIT {
        let (points, which) = if i < PER_DIGIT { (&shapes.0, -1.0) } else { (&shapes.1, 1.0) };
        let point = points[i % PER_DIGIT];
        (centre + vec2((point.x + which * gap) * height, point.y * height), DIGITS + noise(i, 12) * 0.35, 0.6)
    } else {
        let n = i - 2 * PER_DIGIT;
        // A round dot: one in the middle, the rest in two circles.
        let (r, a) = match n {
            0 => (0.0, 0.0),
            1..=5 => (0.022, n as f32 / 5.0 * TAU),
            _ => (0.047, (n - 6) as f32 / 10.0 * TAU),
        };
        let dot = centre + vec2(0.0, 0.44 * height) + Vec2::angled(a + t * 1.5) * r * height;
        (dot, DOT + noise(i, 12) * 0.15, 0.45)
    };
    let k = smooth((t - start) / long);
    if k > 0.0 {
        // A curving path rather than a straight line.
        let straight = at + (target - at) * k;
        let swing = (target - at).rot90() * (k * PI).sin() * 0.18;
        at = straight + swing;
    }
    // Alive even when holding a shape.
    at += vec2((t * 5.0 + noise(i, 13) * TAU).sin(), (t * 4.3 + noise(i, 14) * TAU).cos()) * (height * 0.006);
    // And away.
    if t > OUT {
        let gone = ((t - OUT) / (SECS - OUT)).clamp(0.0, 1.0);
        let away = (at - centre).normalized() + Vec2::angled(noise(i, 15) * TAU) * 0.6;
        at += away * gone * gone * height * (0.8 + noise(i, 16));
    }
    at
}

fn fireflies(p: &egui::Painter, screen: Rect, c: Pos2, side: f32, t: f32, leave: f32) {
    let shapes = (six(), seven());
    let mut lights = Lights::new(p.ctx());
    let mut cores = Vec::with_capacity(FLIES);
    for i in 0..FLIES {
        let born = ((t - noise(i, 1) * 0.4) / 0.35).clamp(0.0, 1.0);
        // The dot's fireflies stay out of sight until it's time.
        let shown = if i < 2 * PER_DIGIT { born } else { smooth((t - DOT + 0.1) / 0.25) };
        if shown <= 0.0 {
            continue;
        }
        // Each glows and dims at its own pace, less once it is part of a digit.
        let settled = smooth((t - DIGITS - 0.3) / 0.6);
        let blink = 1.0 - (0.45 - 0.3 * settled) * (0.5 + 0.5 * (t * (2.0 + noise(i, 17) * 4.0) + noise(i, 18) * TAU).sin());
        let a = shown * blink * leave;
        let size = 1.1 + noise(i, 19) * 1.3;
        let at = place(i, t, screen, c, side, &shapes);
        // A short tail behind it as it flies.
        for (back, part) in [(0.035, 0.30), (0.07, 0.15)] {
            let was = place(i, (t - back).max(0.0), screen, c, side, &shapes);
            if was.distance(at) > size {
                lights.add(was, size * 3.0, theme::with_alpha(Color32::WHITE, a * part));
            }
        }
        lights.add(at, size * 7.0, theme::with_alpha(Color32::WHITE, a * 0.30));
        lights.add(at, size * 2.8, theme::with_alpha(Color32::WHITE, a * 0.65));
        cores.push((at, size, a));
    }
    // A flash as the dot lands.
    let flash = ((t - DOT - 0.38) / 0.7).clamp(0.0, 1.0);
    if flash > 0.0 && flash < 1.0 {
        let height = (screen.height() * 0.36).min(screen.width() * 0.34).min(300.0);
        let dot = screen.center() + vec2(0.0, 0.44 * height);
        lights.add(dot, height * (0.15 + 0.35 * flash), theme::with_alpha(Color32::WHITE, (1.0 - flash) * 0.8 * leave));
        p.circle_stroke(dot, height * (0.08 + 0.40 * out_quart(flash)), egui::Stroke::new(2.0 * (1.0 - flash), theme::with_alpha(Color32::WHITE, (1.0 - flash) * 0.6 * leave)));
    }
    p.add(lights.shape());
    for (at, size, a) in cores {
        p.circle_filled(at, size, theme::with_alpha(Color32::WHITE, a));
    }
}
