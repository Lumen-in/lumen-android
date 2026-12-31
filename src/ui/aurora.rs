//! Lumen 6.7's living glass: a gradient of the song's colours that never stands still,
//! a light travelling round the rim of glass panes, and soft glows.
//!
//! Each is one mesh of a few hundred vertices worked out on the CPU, so it costs next to
//! nothing to draw. With animations off they hold still.

use std::f32::consts::{FRAC_PI_2, PI, TAU};

use eframe::egui::{self, Color32, Mesh, Pos2, Rect, Shape, TextureHandle, TextureOptions, ecolor::Hsva, pos2, vec2};

use crate::theme;

/// The clock everything here moves on: stopped with animations off.
pub(super) fn time(ctx: &egui::Context) -> f32 {
    if theme::anim_off() { 0.0 } else { ctx.input(|i| i.time) as f32 }
}

/// Asks for the next frame while the window has focus, so the colours keep flowing.
pub(super) fn keep_moving(ctx: &egui::Context, millis: u64) {
    if !theme::anim_off() && ctx.input(|i| i.focused) {
        super::pace::repaint_after(ctx, std::time::Duration::from_millis(millis));
    }
}

/// The song's three colours, or three made from `accent` where they aren't followed.
pub(super) fn palette(accent: Color32) -> [Color32; 3] {
    theme::song_colours().unwrap_or_else(|| {
        let base = Hsva::from(accent);
        let (hue, sat) = if base.s > 0.2 { (base.h, base.s.max(0.6)) } else { (0.96, 0.7) };
        [0.0f32, 0.10, -0.13].map(|turn| Color32::from(Hsva::new((hue + turn).rem_euclid(1.0), sat, 0.92, 1.0)))
    })
}

/// The colour at `phase`, going round the three of `p` and back to the first.
fn cycle(p: [Color32; 3], phase: f32) -> Color32 {
    let x = phase.rem_euclid(1.0) * 3.0;
    let i = x as usize % 3;
    let k = x.fract();
    // Eased, so there is no crease where one colour hands over to the next.
    theme::lerp_color(p[i], p[(i + 1) % 3], k * k * (3.0 - 2.0 * k))
}

/// Where the gradient is at (`u`, `v`) of a surface, at `t` seconds: slow swells laid
/// over a steady drift.
fn field(u: f32, v: f32, t: f32) -> f32 {
    u * 0.55 + v * 0.40 + 0.22 * (v * 3.4 + t * 0.53).sin() + 0.18 * (u * 4.1 - t * 0.37).sin() + 0.12 * ((u + v) * 5.0 + t * 0.71).sin() - t * 0.085
}

/// How far a rounded rectangle's side is pulled in at height `y`.
fn inset(rect: Rect, radius: f32, y: f32) -> f32 {
    let d = (rect.top() + radius - y).max(y - (rect.bottom() - radius)).max(0.0).min(radius);
    radius - (radius * radius - d * d).max(0.0).sqrt()
}

/// The flowing gradient over `rect`, its corners rounded by `radius`, `alpha` seen.
pub(super) fn flow(rect: Rect, radius: f32, palette: [Color32; 3], t: f32, alpha: f32) -> Shape {
    const COLS: usize = 24;
    if alpha <= 0.004 || !rect.is_positive() {
        return Shape::Noop;
    }
    let radius = radius.clamp(0.0, rect.width().min(rect.height()) / 2.0);
    // Rows: even ones, and more through the rounded ends so the curve stays smooth.
    let mut rows: Vec<f32> = (0..=18).map(|i| rect.top() + rect.height() * i as f32 / 18.0).collect();
    if radius > 0.0 {
        for i in 0..=8 {
            let y = radius * (1.0 - (i as f32 / 8.0 * FRAC_PI_2).cos());
            rows.push(rect.top() + y);
            rows.push(rect.bottom() - y);
        }
        rows.sort_by(f32::total_cmp);
        rows.dedup_by(|a, b| (*a - *b).abs() < 0.25);
    }
    let mut mesh = Mesh::default();
    mesh.vertices.reserve(rows.len() * (COLS + 1));
    for &y in &rows {
        let pull = inset(rect, radius, y);
        let (left, right) = (rect.left() + pull, rect.right() - pull);
        for c in 0..=COLS {
            let x = egui::lerp(left..=right, c as f32 / COLS as f32);
            let u = (x - rect.left()) / rect.width();
            let v = (y - rect.top()) / rect.height();
            mesh.colored_vertex(pos2(x, y), theme::with_alpha(cycle(palette, field(u, v, t)), alpha));
        }
    }
    let stride = (COLS + 1) as u32;
    for r in 0..rows.len() as u32 - 1 {
        for c in 0..COLS as u32 {
            let a = r * stride + c;
            mesh.add_triangle(a, a + 1, a + stride);
            mesh.add_triangle(a + 1, a + stride + 1, a + stride);
        }
    }
    Shape::mesh(mesh)
}

/// Points round a rounded rectangle, clockwise, each with its outward direction.
fn outline(rect: Rect, radius: f32) -> Vec<(Pos2, egui::Vec2)> {
    const ARC: usize = 10;
    const SIDE: usize = 14;
    let r = radius.clamp(0.0, rect.width().min(rect.height()) / 2.0);
    let mut out = Vec::with_capacity(4 * (ARC + SIDE + 1));
    let corners = [
        (pos2(rect.right() - r, rect.top() + r), -FRAC_PI_2),
        (pos2(rect.right() - r, rect.bottom() - r), 0.0),
        (pos2(rect.left() + r, rect.bottom() - r), FRAC_PI_2),
        (pos2(rect.left() + r, rect.top() + r), PI),
    ];
    for (k, &(centre, from)) in corners.iter().enumerate() {
        for i in 0..=ARC {
            let dir = egui::Vec2::angled(from + FRAC_PI_2 * i as f32 / ARC as f32);
            out.push((centre + dir * r, dir));
        }
        // The straight side that follows, cut up so the light can move along it.
        let (next, next_from) = corners[(k + 1) % 4];
        let dir = egui::Vec2::angled(from + FRAC_PI_2);
        let (a, b) = (centre + dir * r, next + egui::Vec2::angled(next_from) * r);
        for i in 1..SIDE {
            out.push((a + (b - a) * (i as f32 / SIDE as f32), dir));
        }
    }
    out
}

/// A band along the outline, from `near` to `far` points outward, coloured by how far
/// round (0..1) each point is.
fn band(rect: Rect, radius: f32, near: f32, far: f32, color: impl Fn(f32) -> (Color32, Color32)) -> Shape {
    let points = outline(rect, radius);
    let mut lengths = Vec::with_capacity(points.len());
    let mut total = 0.0;
    for i in 0..points.len() {
        lengths.push(total);
        total += points[i].0.distance(points[(i + 1) % points.len()].0);
    }
    let mut mesh = Mesh::default();
    for (i, &(p, dir)) in points.iter().enumerate() {
        let (inner, outer) = color(lengths[i] / total.max(1.0));
        mesh.colored_vertex(p + dir * near, inner);
        mesh.colored_vertex(p + dir * far, outer);
    }
    let n = points.len() as u32;
    for i in 0..n {
        let (a, b) = (2 * i, 2 * ((i + 1) % n));
        mesh.add_triangle(a, a + 1, b);
        mesh.add_triangle(b, a + 1, b + 1);
    }
    Shape::mesh(mesh)
}

/// The rim of a glass pane: a faint bright lip, with two lights going slowly round it.
pub(super) fn rim(rect: Rect, radius: f32, width: f32, t: f32, alpha: f32) -> Shape {
    band(rect, radius, -width, 0.0, |s| {
        let lit = |phase: f32| (((s - phase) * TAU).cos() * 0.5 + 0.5).powi(14);
        let a = (0.20 + 0.75 * lit(t * 0.11) + 0.45 * lit(t * 0.11 + 0.5)).min(1.0) * alpha;
        (theme::with_alpha(Color32::WHITE, a * 0.7), theme::with_alpha(Color32::WHITE, a))
    })
}

/// A glow in the flowing colours round the outside of a pane, `reach` points out.
pub(super) fn halo(rect: Rect, radius: f32, reach: f32, palette: [Color32; 3], t: f32, alpha: f32) -> Shape {
    band(rect, radius, 0.0, reach, |s| (theme::with_alpha(cycle(palette, s - t * 0.09), alpha), Color32::TRANSPARENT))
}

fn sprite_texture(ctx: &egui::Context) -> TextureHandle {
    let id = egui::Id::unique("aurora-glow-sprite");
    if let Some(t) = ctx.data(|d| d.get_temp::<TextureHandle>(id)) {
        return t;
    }
    const SIDE: usize = 64;
    let pixels = (0..SIDE * SIDE)
        .map(|i| {
            let (x, y) = ((i % SIDE) as f32, (i / SIDE) as f32);
            let d = vec2(x - 31.5, y - 31.5).length() / 31.5;
            let a = (1.0 - d).clamp(0.0, 1.0).powf(2.2);
            Color32::from_white_alpha((a * 255.0) as u8)
        })
        .collect();
    let t = ctx.load_texture("aurora-glow-sprite", egui::ColorImage::new([SIDE, SIDE], pixels), TextureOptions::LINEAR);
    ctx.data_mut(|d| d.insert_temp(id, t.clone()));
    t
}

/// Many round lights drawn in one go.
pub(super) struct Lights(Mesh);

impl Lights {
    pub(super) fn new(ctx: &egui::Context) -> Self {
        Self(Mesh::with_texture(sprite_texture(ctx).id()))
    }

    pub(super) fn add(&mut self, at: Pos2, radius: f32, color: Color32) {
        self.0.add_rect_with_uv(Rect::from_center_size(at, vec2(radius, radius) * 2.0), Rect::from_min_max(pos2(0.0, 0.0), pos2(1.0, 1.0)), color);
    }

    pub(super) fn shape(self) -> Shape {
        Shape::mesh(self.0)
    }
}

/// A whole liquid-glass pane: what's behind frosted, the colours flowing inside, light
/// caught along the top and travelling round the rim.
pub(super) fn pane(painter: &egui::Painter, rect: Rect, radius: f32, palette: [Color32; 3], opacity: f32, tint: f32) {
    let ctx = painter.ctx().clone();
    let t = time(&ctx);
    let light = theme::light();
    painter.add(halo(rect, radius, 7.0, palette, t, (0.30 + 0.08 * (t * 1.4).sin()) * opacity));
    if crate::shader::glass_ready() {
        crate::shader::frost(painter, rect, crate::shader::Frost { look: [20.0, 1.6, 1.0], radius, opacity, fade: 0.0 });
    }
    painter.rect_filled(rect, radius, Color32::from_white_alpha(((if light { 70.0 } else { 14.0 }) * opacity) as u8));
    painter.add(flow(rect, radius, palette, t, tint * opacity));
    // A soft highlight drifting across, and the shine along the top.
    let inside = painter.with_clip_rect(rect.shrink(2.0).intersect(painter.clip_rect()));
    let mut lights = Lights::new(&ctx);
    let x = rect.left() + rect.width() * (0.5 + 0.45 * (t * 0.45).sin());
    let spot = rect.height().min(rect.width()).max(60.0);
    lights.add(pos2(x, rect.top() + spot * 0.1), spot * 0.9, theme::with_alpha(Color32::WHITE, 0.10 * opacity));
    inside.add(lights.shape());
    inside.add(super::karaoke::aura_mesh(Rect::from_center_size(pos2(rect.center().x, rect.top()), vec2(rect.width() * 1.1, rect.height().min(90.0) * 0.8)), theme::with_alpha(Color32::WHITE, 0.14 * opacity)));
    painter.add(rim(rect, radius, 1.4, t, 0.75 * opacity));
}
