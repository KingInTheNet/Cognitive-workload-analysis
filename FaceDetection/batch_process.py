import os
import glob
from face_detection_video import VideoFaceDetector

def batch_process_videos(input_dir, output_dir, use_dnn=False):
    """
    Process multiple videos in a directory

    Args:
        input_dir: Directory containing video files
        output_dir: Directory to save processed videos and logs
        use_dnn: Whether to use DNN detection method
    """
    # Create output directory
    if not os.path.exists(output_dir):
        os.makedirs(output_dir)

    # Find video files
    video_extensions = ['*.mp4', '*.avi', '*.mov', '*.mkv', '*.wmv']
    video_files = []
    for ext in video_extensions:
        video_files.extend(glob.glob(os.path.join(input_dir, ext)))

    if not video_files:
        print(f"No video files found in {input_dir}")
        return

    print(f"🎬 Found {len(video_files)} video files")

    # Initialize detector
    detector = VideoFaceDetector(use_dnn=use_dnn)

    # Process each video
    for i, video_path in enumerate(video_files, 1):
        filename = os.path.basename(video_path)
        name, ext = os.path.splitext(filename)

        output_video = os.path.join(output_dir, f"{name}_faces{ext}")
        log_file = os.path.join(output_dir, f"{name}_faces.csv")

        print(f"\n📹 Processing {i}/{len(video_files)}: {filename}")

        try:
            detector.process_video(
                video_source=video_path,
                output_video=output_video,
                log_file=log_file,
                show_live=False  # Don't show video during batch processing
            )
            print(f"✅ Completed: {filename}")

        except Exception as e:
            print(f"❌ Error processing {filename}: {e}")

if __name__ == "__main__":
    input_directory = '/home/viti1igo/Documents/Projects/CVMWL/FaceDetection/video_input'
    output_directory = '/home/viti1igo/Documents/Projects/CVMWL/FaceDetection/video_output'

    if not output_directory:
        output_directory = "processed_videos"

    # method = input("Use DNN method? (y/n): ").lower().startswith('y')

    batch_process_videos(input_directory, output_directory, use_dnn=True)