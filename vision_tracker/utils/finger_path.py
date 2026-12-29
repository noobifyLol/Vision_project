import cv2 as cv
import numpy as np

MAX_DISAGREE = 40  # pixels the forward and backward paths may differ
MAX_STEP = 60      # pixels a finger may move when its path is not known
MAX_LOST = 20      # webcam frames (about 0.7 s) the hand may be missing before the line ends
CONFIRM = 3        # AI results in a row before a new line starts, so false hands are ignored


def is_pointing(hand):
    """True when the index finger is straight and long enough. hand: 21 (x, y) points."""
    hand = np.asarray(hand, dtype=float)[:, :2]
    finger = hand[5:9]  # knuckle to fingertip
    length = np.linalg.norm(np.diff(finger, axis=0), axis=1).sum()
    straight = np.linalg.norm(finger[3] - finger[0])
    palm = np.linalg.norm(hand[5] - hand[0])
    return bool(palm > 0 and straight > 0.85 * length and straight > 0.45 * palm)


def small_gray(image):
    # half size and gray is enough to follow a fingertip, and much faster
    return cv.cvtColor(cv.resize(image, None, fx=0.5, fy=0.5), cv.COLOR_BGR2GRAY)


def _follow(frames, start):
    # follows one point from frame to frame with optical flow. None if it gets lost
    point = np.array([[start]], dtype=np.float32) / 2
    path = [point[0, 0] * 2]
    for before, after in zip(frames, frames[1:]):
        point, found, _ = cv.calcOpticalFlowPyrLK(
            before, after, point, None, winSize=(21, 21), maxLevel=3)
        if point is None or not found[0, 0]:
            return None
        path.append(point[0, 0] * 2)
    return np.array(path, dtype=float)


def _connect(frames, start, end):
    # the path from start to end, or None if the two points do not belong together
    forward, backward = _follow(frames, start), _follow(frames[::-1], end)
    if forward is not None and backward is not None:
        backward = backward[::-1]
        if np.linalg.norm(forward - backward, axis=1).max() <= MAX_DISAGREE:
            # trust forward near the start and backward near the end
            weight = np.linspace(0, 1, len(frames))[:, None]
            return (forward * (1 - weight) + backward * weight)[1:]
    if np.linalg.norm(end - start) <= MAX_STEP:
        return np.array([end])
    return None


class FingerTracker(object):
    """Turns shaky AI results into one steady line."""

    def __init__(self):
        self._frames = []    # small frames since the last good fingertip
        self._tip = None     # last good fingertip, None when no line is active
        self._smooth = None  # last point that was sent
        self._waiting = []   # fingertips that may become a new line

    def update(self, images, hands):
        """images: frames since the last call, newest last. hands: landmarks of every hand.

        Returns (tip, path, jump). jump is True when path starts a new line.
        """
        self._frames += [small_gray(image) for image in images]
        tips = [np.array(hand[8][:2], dtype=float) for hand in hands if is_pointing(hand)]

        if self._tip is not None:
            for tip in sorted(tips, key=lambda t: np.linalg.norm(t - self._tip)):
                path = _connect(self._frames, self._tip, tip)
                if path is not None:
                    self._tip, self._frames, self._waiting = tip, self._frames[-1:], []
                    return tip, self._steady(path), False
            if len(self._frames) <= MAX_LOST:
                return None, [], False  # wait, the hand is often back a moment later
            self._tip = None
        self._frames = self._frames[-1:]

        # no active line: wait until the same finger was seen a few times in a row
        if not tips:
            self._waiting = []
            return None, [], False
        if self._waiting:
            tip = min(tips, key=lambda t: np.linalg.norm(t - self._waiting[-1]))
            if np.linalg.norm(tip - self._waiting[-1]) > 2 * MAX_STEP:
                self._waiting = []
        else:
            tip = tips[0]
        self._waiting.append(tip)
        if len(self._waiting) < CONFIRM:
            return None, [], False
        path, self._waiting = np.array(self._waiting), []
        self._tip, self._smooth = tip, None
        return tip, self._steady(path), True

    def _steady(self, path):
        # small shakes are smoothed a lot, fast moves only a little so the line keeps up
        result = []
        for point in path:
            if self._smooth is None:
                self._smooth = point
            distance = np.linalg.norm(point - self._smooth)
            self._smooth = self._smooth + (point - self._smooth) * min(1.0, 0.15 + distance / 40)
            result.append(self._smooth.round().astype(int).tolist())
        return result
