from math import atan2, cos, pi, sin

import cv2 as cv
import numpy as np

from utils.finger_path import MAX_LOST, is_pointing, small_gray
from utils.utils import normalize_radians

PALM_POINTS = [0, 1, 2, 3, 5, 6, 9, 10, 13, 14, 17, 18]  # points that move little with the fingers


def hand_area(landmarks, width, height):
    """Where to look for this hand in the next frame.

    landmarks: 21 (x, y) points in pixels.
    Returns the same values as PalmDetection: size, rotation, center x, center y.
    """
    points = np.asarray(landmarks, dtype=float)[:, :2]
    direction = (points[5] + 2 * points[9] + points[13]) / 4 - points[0]  # wrist to knuckles
    rotation = normalize_radians(0.5 * pi - atan2(-direction[1], direction[0]))

    # box around the palm, turned so that the hand points up
    turn = np.array([[cos(rotation), sin(rotation)], [-sin(rotation), cos(rotation)]])
    turned = points[PALM_POINTS] @ turn.T
    low, high = turned.min(axis=0), turned.max(axis=0)
    center = (low + high) / 2
    center[1] -= 0.1 * (high[1] - low[1])  # a bit towards the fingers
    size = 2.0 * (high - low).max()
    x, y = center @ turn
    return [size / width, rotation, x / width, y / height]


def drop_overlaps(hands, width, height):
    """Two boxes on the same hand confuse the tracker, so keep only the bigger one."""
    kept = []
    for hand in sorted(hands, key=lambda hand: -hand[0]):
        if all(np.hypot((hand[2] - other[2]) * width, (hand[3] - other[3]) * height)
               > 0.5 * other[0] * width for other in kept):
            kept.append(list(hand))
    return kept


class HandFollower(object):
    """Remembers where a pointing hand is, for when the palm detector misses it."""

    def __init__(self, min_size=0):
        self._min_size = min_size  # pixels, smaller hands are ignored
        self._hand = None   # last known 21 points
        self._gray = None   # small picture they belong to
        self._missed = 0    # webcam frames since the hand was really seen

    def add_missed(self, images, hands):
        """images: frames since the last call. hands: result of PalmDetection.

        Returns hands, plus the followed hand if the palm detector did not find it.
        """
        height, width = images[-1].shape[:2]
        grays = [small_gray(image) for image in images]
        if self._hand is not None:
            self._move([self._gray, *grays])
            self._missed += len(images)
            if self._missed > MAX_LOST:
                self._hand = None
        self._gray = grays[-1]

        hands = drop_overlaps(hands, width, height)
        if self._hand is not None:
            area = hand_area(self._hand, width, height)
            near = any(np.hypot((area[2] - hand[2]) * width, (area[3] - hand[3]) * height)
                       < 0.5 * max(area[0], hand[0]) * width for hand in hands)
            if not near and 0 < area[2] < 1 and 0 < area[3] < 1:
                hands.append(area)
        return hands

    def seen(self, hands):
        """hands: landmarks of every hand that was found in the newest frame."""
        hands = [np.array(hand, dtype=float)[:, :2] for hand in hands if is_pointing(hand)]
        hands = [hand for hand in hands if self._size_ok(hand)]
        if hands:
            if self._hand is not None:  # stay with the same hand
                hands.sort(key=lambda hand: np.linalg.norm(hand[9] - self._hand[9]))
            self._hand, self._missed = hands[0], 0

    def _size_ok(self, hand):
        # a hand does not suddenly shrink, so a much smaller one is a mistake
        size = hand_area(hand, 1, 1)[0]
        return size >= self._min_size and (
            self._hand is None or size > 0.6 * hand_area(self._hand, 1, 1)[0])

    def _move(self, grays):
        # moves the hand along with the picture, by the middle value of its palm points
        points = (self._hand[PALM_POINTS] / 2).astype(np.float32)[:, None]
        for before, after in zip(grays, grays[1:]):
            moved, found, _ = cv.calcOpticalFlowPyrLK(
                before, after, points, None, winSize=(21, 21), maxLevel=3)
            good = found[:, 0] == 1
            if good.sum() < 4:
                return
            step = np.median((moved - points)[good], axis=0)
            points = points + step
            self._hand = self._hand + step[0] * 2
