import Poco from "commodetto/Poco";
import Message from "pebble/message";
import Button from "pebble/button";
import Vibes from "pebble/vibes";
import Timer from "timer";

const render = new Poco(screen);
const black = render.makeColor(0, 0, 0);
const white = render.makeColor(255, 255, 255);

const exFont = new render.Font("Gothic-Bold", 28);
const smallFont = new render.Font("Gothic-Regular", 24);
const bigFont = new render.Font("Bitham-Bold", 42);
const hintFont = new render.Font("Gothic-Regular", 14);

const EXTEND_SECONDS = 90;
const HOLD_MS = 500;

let exerciseName = "";
let targetText = "";
let setLabel = "";
let remaining = 0;
let running = false;

function two(n) {
	return n < 10 ? "0" + n : "" + n;
}

function formatTime(sec) {
	const m = Math.floor(sec / 60);
	const s = sec % 60;
	return m + ":" + two(s);
}

function drawCentered(text, font, y) {
	if (!text) return;
	const w = render.getTextWidth(text, font);
	render.drawText(text, font, black, (render.width - w) / 2, y);
}

function draw() {
	render.begin();
	render.fillRectangle(white, 0, 0, render.width, render.height);

	if (exerciseName === "") {
		drawCentered("All done", exFont, (render.height - exFont.height) / 2);
	} else {
		drawCentered(exerciseName, exFont, 4);
		drawCentered(targetText, smallFont, 44);
		drawCentered(setLabel, smallFont, 76);
		if (running) {
			drawCentered(formatTime(remaining), bigFont, 112);
		} else {
			drawCentered("Ready", bigFont, 112);
		}
		drawCentered("Easy / Next (hold +Time) / Hard", hintFont, render.height - 22);
	}

	render.end();
}

watch.addEventListener("secondchange", function () {
	if (running && remaining > 0) {
		remaining -= 1;
		if (remaining <= 0) {
			remaining = 0;
			running = false;
			Vibes.doublePulse();
		}
		draw();
	}
});

const message = new Message({
	keys: new Map([
		["EXERCISE", 0],
		["TARGET", 1],
		["SETLABEL", 2],
		["DURATION", 3],
		["RUNNING", 4],
		["CMD", 10],
	]),
	onReadable() {
		const m = this.read();
		if (m.has("EXERCISE")) exerciseName = m.get("EXERCISE");
		if (m.has("TARGET")) targetText = m.get("TARGET");
		if (m.has("SETLABEL")) setLabel = m.get("SETLABEL");
		if (m.has("DURATION")) remaining = m.get("DURATION");
		if (m.has("RUNNING")) running = m.get("RUNNING") === 1;
		draw();
	},
});

function send(cmd) {
	try {
		message.write(new Map([["CMD", cmd]]));
	} catch (e) {
		console.log("send failed: " + e);
	}
}

new Button({
	types: ["up"],
	onPush(down) {
		if (down) send(1);
	},
});

let holdTimer = null;

function extendRest() {
	if (!running) return;

	remaining += EXTEND_SECONDS;
	draw();
	send(3);
}

new Button({
	types: ["select"],
	onPush(down) {
		if (down) {
			Timer.clear(holdTimer);
			holdTimer = Timer.set(function () {
				holdTimer = null;
				extendRest();
			}, HOLD_MS);
		} else if (holdTimer !== null) {
			Timer.clear(holdTimer);
			holdTimer = null;
			send(4);
		}
	},
});

new Button({
	types: ["down"],
	onPush(down) {
		if (down) send(2);
	},
});

draw();
