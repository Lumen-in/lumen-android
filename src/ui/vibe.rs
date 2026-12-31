//! The song's mood colours: taken from its cover, turned a step with every lyric line, and
//! eased between, so the backdrop, ring and glows change together.

use eframe::egui::{self, Color32, Id, Rect, Ui, ecolor::Hsva, pos2, vec2};

use crate::theme;

const LINE: &str = "vibe-line";
const COLORS: &str = "vibe-colors";
const PULSE: &str = "vibe-pulse";

/// The lyric line being sung: each new one turns the colours and pulses the ring.
pub(super) fn set_line(ctx: &egui::Context, line: usize) {
    let now = ctx.input(|i| i.time);
    ctx.data_mut(|d| {
        if d.get_temp::<usize>(Id::unique(LINE)) != Some(line) {
            d.insert_temp(Id::unique(LINE), line);
            d.insert_temp(Id::unique(PULSE), now);
        }
    });
}

/// 1 just as a line starts, easing to 0.
pub(super) fn pulse(ctx: &egui::Context) -> f32 {
    if theme::anim_off() {
        return 0.0;
    }
    let since = ctx.data(|d| d.get_temp::<f64>(Id::unique(PULSE))).map_or(10.0, |at| (ctx.input(|i| i.time) - at) as f32);
    let k = (1.0 - since / 0.8).clamp(0.0, 1.0);
    k * k
}

/// Works out this frame's colours. A grey cover has no colour to give, so the song gets
/// one of its own from its id.
pub(super) fn update(ctx: &egui::Context, accent: Color32, song: &str) {
    let base = Hsva::from(accent);
    let hue = if base.s > 0.25 && base.v > 0.15 {
        base.h
    } else {
        let seed = song.bytes().fold(2_166_136_261u32, |h, b| (h ^ b as u32).wrapping_mul(16_777_619));
        (seed % 360) as f32 / 360.0
    };
    let line = ctx.data(|d| d.get_temp::<usize>(Id::unique(LINE))).unwrap_or(0);
    let turn = [0.0, 0.09, -0.08, 0.16, -0.14, 0.05][line % 6];
    let secs = if theme::anim_off() { 0.0 } else { 0.9 };
    // Following the cover, they're its own colours, changing places line by line.
    let song = theme::song_colours();
    let mut out = [Color32::WHITE; 3];
    for (i, (shift, sat, val)) in [(0.0, 0.75, 1.0), (0.11, 0.65, 1.0), (-0.12, 0.85, 0.85)].into_iter().enumerate() {
        let target = match song {
            Some(p) => p[(i + line) % 3],
            None => Color32::from(Hsva::new((hue + turn + shift).rem_euclid(1.0), sat, val, 1.0)),
        };
        let mut ch = [0u8; 3];
        for (j, v) in [target.r(), target.g(), target.b()].into_iter().enumerate() {
            ch[j] = ctx.animate_value_with_time(Id::unique(("vibe", i, j)), v as f32, secs).round() as u8;
        }
        out[i] = Color32::from_rgb(ch[0], ch[1], ch[2]);
    }
    ctx.data_mut(|d| d.insert_temp(Id::unique(COLORS), out));
}

pub(super) fn colors(ctx: &egui::Context) -> [Color32; 3] {
    ctx.data(|d| d.get_temp(Id::unique(COLORS))).unwrap_or([Color32::from_rgb(255, 60, 90), Color32::from_rgb(255, 130, 80), Color32::from_rgb(180, 40, 140)])
}

/// Drifting colour over the whole backdrop. `glass` (0 to 1) turns it into liquid glass:
/// the colour and art under it frosted, with light moving across.
pub(super) fn backdrop(ui: &Ui, rect: Rect, clip: Rect, glass: f32) {
    let ctx = ui.ctx();
    let time = if theme::anim_off() { 0.0 } else { ui.input(|i| i.time) as f32 };
    let painter = ui.painter_at(clip);
    let [a, b, c] = colors(ctx);
    let light = if theme::light() { 0.5 } else { 1.0 };
    let (w, h) = (rect.width(), rect.height());
    let strength = (0.16 + 0.16 * glass) * light;
    painter.rect_filled(rect, 0.0, theme::with_alpha(a, 0.10 * light));
    // The song's colours, always on the move.
    painter.add(super::aurora::flow(rect, 0.0, [a, b, c], time, (0.24 + 0.06 * glass) * light));
    for (x, y, sx, sy, size, color) in [(0.18, 0.22, 0.31, 0.23, 0.85, a), (0.82, 0.30, 0.22, 0.29, 0.75, b), (0.55, 0.88, 0.27, 0.19, 0.95, c), (0.45, 0.45, 0.17, 0.37, 0.55, b)] {
        let at = pos2(rect.left() + w * (x + 0.14 * (time * sx + y * 9.0).sin()), rect.top() + h * (y + 0.14 * (time * sy + x * 7.0).cos()));
        let r = Rect::from_center_size(at, vec2(w * size, h * size));
        painter.add(super::karaoke::aura_mesh(r, theme::with_alpha(color, strength)));
    }
    if glass > 0.001 {
        crate::shader::frost(&painter, rect, crate::shader::Frost { look: [7.0, 1.35, 1.0], radius: 0.0, opacity: glass * ui.opacity(), fade: 0.0 });
        // Liquid light sliding over the glass.
        for (speed, y, color) in [(0.07, 0.25, Color32::WHITE), (-0.05, 0.75, a)] {
            let x = (time * speed).rem_euclid(1.4) - 0.2;
            let r = Rect::from_center_size(pos2(rect.left() + w * x, rect.top() + h * (y + 0.06 * (time * 0.4).sin())), vec2(w * 0.55, h * 0.22));
            painter.add(super::karaoke::aura_mesh(r, theme::with_alpha(color, 0.07 * glass)));
        }
    }
    if !theme::anim_off() && ui.input(|i| i.focused) {
        super::pace::repaint_after(ctx, std::time::Duration::from_millis(16));
    }
}
