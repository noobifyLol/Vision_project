"""Helpers that keep the live video from lagging.

LatestFrameCamera: reads the webcam in the background and keeps only the newest frame.
JavaStreamer:      sends each finished frame and its data to the Java app over a local socket.
"""
import json
import socket
import struct
import threading
from collections import deque

import cv2 as cv


class LatestFrameCamera(object):
    """Drop-in for cv.VideoCapture.read() that never returns an old, queued frame.

    skipped holds the frames between the last two read() calls (at most 30).
    """

    def __init__(self, cap):
        self._cap = cap
        self._cond = threading.Condition()
        self._frames = deque(maxlen=31)
        self.skipped = []
        self._ok = True
        self._running = True
        self._thread = threading.Thread(target=self._loop, daemon=True)
        self._thread.start()

    def _loop(self):
        while self._running:
            ok, frame = self._cap.read()
            with self._cond:
                self._ok = ok
                if ok:
                    self._frames.append(frame)
                self._cond.notify()
            if not ok:
                break

    def read(self):
        """Wait for a frame that has not been returned yet."""
        with self._cond:
            self._cond.wait_for(lambda: self._frames or not self._ok)
            if not self._ok:
                return False, None
            *self.skipped, frame = self._frames
            self._frames.clear()
            return True, frame

    def release(self):
        self._running = False
        self._thread.join(timeout=2)
        self._cap.release()


class JavaStreamer(object):
    """Serves frames to one Java client on this computer only (127.0.0.1).

    Each message is: JSON length, JSON bytes, JPEG length, JPEG bytes, clean JPEG length,
    clean JPEG bytes. The clean JPEG has no hand lines or labels, so text on it can be read.
    Lengths are 4-byte big-endian ints, which is what Java's DataInputStream.readInt() expects.
    """

    def __init__(self, port=5005, jpeg_quality=80):
        self._jpeg_params = [cv.IMWRITE_JPEG_QUALITY, jpeg_quality]
        self._clean_params = [cv.IMWRITE_JPEG_QUALITY, 95]  # sharper, for reading text
        self._cond = threading.Condition()
        self._latest = None
        self._server = socket.create_server(('127.0.0.1', port))
        threading.Thread(target=self._loop, daemon=True).start()

    def send(self, image, data, clean_image):
        """Hand over the newest frame and return at once. An unsent older frame is replaced."""
        with self._cond:
            self._latest = (image, data, clean_image)
            self._cond.notify()

    def _loop(self):
        while True:
            try:
                client, _ = self._server.accept()
            except OSError:  # close() was called
                return
            with client:
                client.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                try:
                    while True:
                        with self._cond:
                            self._cond.wait_for(lambda: self._latest is not None)
                            latest = self._latest
                            self._latest = None
                        client.sendall(self._encode(*latest))
                except OSError:  # Java window was closed; wait for the next one
                    pass

    def _encode(self, image, data, clean_image):
        parts = (
            json.dumps(data).encode('utf-8'),
            cv.imencode('.jpg', image, self._jpeg_params)[1].tobytes(),
            cv.imencode('.jpg', clean_image, self._clean_params)[1].tobytes(),
        )
        return b''.join(struct.pack('>I', len(part)) + part for part in parts)

    def close(self):
        self._server.close()
