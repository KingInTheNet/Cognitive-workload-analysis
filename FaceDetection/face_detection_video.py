
import cv2
import csv
import time
import os
from datetime import datetime

class VideoFaceDetector:
    def __init__(self, use_dnn=False):
        """
        Initialize the face detection system

        Args:
            use_dnn (bool): True for DNN-based detection, False for Haar cascades
        """
        self.use_dnn = use_dnn
        self.setup_detector()

    def setup_detector(self):
        """Setup face detector based on chosen method"""
        if self.use_dnn:
            try:
                # Try to load DNN model
                self.prototxt = "models/deploy.prototxt"
                self.model = "models/res10_300x300_ssd_iter_140000.caffemodel"

                if os.path.exists(self.prototxt) and os.path.exists(self.model):
                    self.net = cv2.dnn.readNetFromCaffe(self.prototxt, self.model)
                    self.confidence_threshold = 0.5
                    print("DNN face detector loaded")
                else:
                    print("DNN model files not found, switching to Haar cascades")
                    self.use_dnn = False
                    self._load_haar()
            except Exception as e:
                print(f"⚠ DNN loading failed: {e}")
                print("⚠ Switching to Haar cascades")
                self.use_dnn = False
                self._load_haar()
        else:
            self._load_haar()

    def _load_haar(self):
        """Load Haar cascade classifier"""
        cascade_file = cv2.data.haarcascades + 'haarcascade_frontalface_default.xml'
        self.face_cascade = cv2.CascadeClassifier(cascade_file)
        if self.face_cascade.empty():
            raise ValueError("Failed to load Haar cascade")
        print("✓ Haar cascade face detector loaded")

    def detect_faces_dnn(self, frame):
        """Detect faces using DNN method"""
        h, w = frame.shape[:2]

        # Create blob from frame
        blob = cv2.dnn.blobFromImage(frame, 1.0, (300, 300), [104, 117, 123])
        self.net.setInput(blob)
        detections = self.net.forward()

        faces = []
        for i in range(detections.shape[2]):
            confidence = detections[0, 0, i, 2]

            if confidence > self.confidence_threshold:
                x1 = int(detections[0, 0, i, 3] * w)
                y1 = int(detections[0, 0, i, 4] * h)
                x2 = int(detections[0, 0, i, 5] * w)
                y2 = int(detections[0, 0, i, 6] * h)

                # Ensure coordinates are within frame bounds
                x1, y1 = max(0, x1), max(0, y1)
                x2, y2 = min(w, x2), min(h, y2)

                width, height = x2 - x1, y2 - y1
                if width > 0 and height > 0:
                    faces.append((x1, y1, width, height, confidence))

        return faces

    def detect_faces_haar(self, frame):
        """Detect faces using Haar cascade"""
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)

        faces = self.face_cascade.detectMultiScale(
            gray,
            scaleFactor=1.1,
            minNeighbors=5,
            minSize=(30, 30),
            flags=cv2.CASCADE_SCALE_IMAGE
        )

        # Convert to format: (x, y, width, height, confidence)
        return [(x, y, w, h, 1.0) for (x, y, w, h) in faces]

    def detect_faces(self, frame):
        """Main face detection method"""
        if self.use_dnn:
            return self.detect_faces_dnn(frame)
        else:
            return self.detect_faces_haar(frame)

    def process_video(self, video_source, output_video=None, log_file="face_log.csv", show_live=True):
        """
        Process video for face detection

        Args:
            video_source: Path to video file or 0 for webcam
            output_video: Path to save processed video (optional)
            log_file: Path to CSV log file
            show_live: Whether to display video in real-time
        """
        # Open video capture
        cap = cv2.VideoCapture(video_source)
        if not cap.isOpened():
            raise ValueError(f"Cannot open video source: {video_source}")

        # Get video properties
        fps = int(cap.get(cv2.CAP_PROP_FPS)) or 30
        width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
        height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))

        print(f"📹 Video info: {width}x{height} @ {fps}fps, {total_frames} frames")

        # Setup video writer if saving output
        if output_video:
            fourcc = cv2.VideoWriter_fourcc(*'mp4v')
            out = cv2.VideoWriter(output_video, fourcc, fps, (width, height))
            print(f"💾 Saving output to: {output_video}")

        # Setup CSV logging
        with open(log_file, 'w', newline='') as csvfile:
            writer = csv.writer(csvfile)
            writer.writerow(['frame', 'timestamp', 'face_id', 'x', 'y', 'width', 'height', 'confidence'])

            frame_count = 0
            start_time = time.time()

            print("🚀 Starting face detection...")

            while True:
                ret, frame = cap.read()
                if not ret:
                    break

                frame_count += 1
                timestamp = time.time() - start_time

                # Detect faces
                faces = self.detect_faces(frame)

                # Log detected faces
                for face_id, (x, y, w, h, conf) in enumerate(faces):
                    writer.writerow([frame_count, f"{timestamp:.3f}", face_id, x, y, w, h, f"{conf:.3f}"])

                # Draw bounding boxes
                for (x, y, w, h, conf) in faces:
                    # Draw rectangle
                    color = (0, 255, 0)  # Green
                    thickness = 2
                    cv2.rectangle(frame, (x, y), (x + w, y + h), color, thickness)

                    # Add confidence label for DNN
                    if self.use_dnn:
                        label = f"Face: {conf:.2f}"
                        cv2.putText(frame, label, (x, y - 10), 
                                   cv2.FONT_HERSHEY_SIMPLEX, 0.6, color, 2)

                # Add frame info
                info = f"Frame: {frame_count}/{total_frames} | Faces: {len(faces)} | FPS: {fps}"
                cv2.putText(frame, info, (10, 30), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 255), 2)

                # Save frame to output video
                if output_video:
                    out.write(frame)

                # Display live video
                if show_live:
                    cv2.imshow('Face Detection', frame)
                    if cv2.waitKey(1) & 0xFF == ord('q'):
                        print("⏹ Stopped by user")
                        break

                # Progress update
                if frame_count % 30 == 0 and total_frames > 0:
                    progress = (frame_count / total_frames) * 100
                    print(f"⏳ Progress: {progress:.1f}% ({frame_count}/{total_frames})")

        # Cleanup
        cap.release()
        if output_video:
            out.release()
        cv2.destroyAllWindows()

        # Final statistics
        total_time = time.time() - start_time
        avg_fps = frame_count / total_time if total_time > 0 else 0

        print(f"\n✅ Processing completed!")
        print(f"📊 Statistics:")
        print(f"   • Frames processed: {frame_count}")
        print(f"   • Processing time: {total_time:.2f}s")
        print(f"   • Average FPS: {avg_fps:.2f}")
        print(f"   • Log saved to: {log_file}")

        return frame_count, total_time

def main():
    """Main function with user interface"""
    print("🎭 OpenCV Face Detection for Video Processing")
    print("=" * 50)

    # Get user inputs
    print("\nVideo Source Options:")
    print("  • Enter video file path (e.g., 'video.mp4')")
    print("  • Enter '0' for webcam")
    video_source = input("📹 Video source: ").strip()

    if video_source == '0':
        video_source = 0
    elif not os.path.exists(video_source):
        print("⚠ Video file not found, using webcam")
        video_source = 0

    # Detection method
    print("\nDetection Methods:")
    print("  1. Haar Cascades (Fast, good for frontal faces)")
    print("  2. DNN (Accurate, handles various angles)")
    method = input("🧠 Choose method (1/2): ").strip()
    use_dnn = method == '2'

    # Output options
    save_video = input("💾 Save processed video? (y/n): ").lower().startswith('y')
    output_video = None
    if save_video:
        output_video = input("📁 Output video path (default: output_faces.mp4): ").strip()
        if not output_video:
            output_video = "output_faces.mp4"

    log_file = input("📄 Log file name (default: face_detection.csv): ").strip()
    if not log_file:
        log_file = "face_detection.csv"

    try:
        # Initialize detector and process video
        detector = VideoFaceDetector(use_dnn=use_dnn)
        detector.process_video(
            video_source=video_source,
            output_video=output_video,
            log_file=log_file,
            show_live=True
        )

    except KeyboardInterrupt:
        print("\n⏹ Interrupted by user")
    except Exception as e:
        print(f"❌ Error: {e}")
        print("\n💡 Troubleshooting:")
        print("  • Check video file path")
        print("  • Ensure webcam is connected")
        print("  • Install: pip install opencv-python")

if __name__ == "__main__":
    main()
