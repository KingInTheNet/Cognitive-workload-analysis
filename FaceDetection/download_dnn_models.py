
import urllib.request
import os

def download_dnn_models():
    """Download DNN face detection model files"""
    print("📥 Downloading DNN face detection models...")

    # Create models directory
    if not os.path.exists('models'):
        os.makedirs('models')
        print("📁 Created models directory")

    # Model URLs
    prototxt_url = "https://raw.githubusercontent.com/opencv/opencv/master/samples/dnn/face_detector/deploy.prototxt"
    model_url = "https://raw.githubusercontent.com/opencv/opencv_3rdparty/dnn_samples_face_detector_20170830/res10_300x300_ssd_iter_140000.caffemodel"

    files = [
        (prototxt_url, "models/deploy.prototxt"),
        (model_url, "models/res10_300x300_ssd_iter_140000.caffemodel")
    ]

    for url, filepath in files:
        try:
            print(f"⬇️  Downloading {os.path.basename(filepath)}...")
            urllib.request.urlretrieve(url, filepath)
            print(f"✅ Downloaded: {filepath}")
        except Exception as e:
            print(f"❌ Failed to download {filepath}: {e}")
            return False

    print("\n🎉 Model files downloaded successfully!")
    print("💡 You can now use DNN detection method")
    return True

def check_models():
    """Check if model files exist"""
    required_files = [
        "models/deploy.prototxt",
        "models/res10_300x300_ssd_iter_140000.caffemodel"
    ]

    missing = [f for f in required_files if not os.path.exists(f)]

    if missing:
        print("⚠️  Missing DNN model files:")
        for f in missing:
            print(f"   • {f}")
        return False
    else:
        print("✅ All DNN model files present")
        return True

if __name__ == "__main__":
    print("🤖 Face Detection Model Setup")
    print("=" * 40)

    if not check_models():
        choice = input("\n📥 Download DNN models? (y/n): ")
        if choice.lower().startswith('y'):
            download_dnn_models()
        else:
            print("💡 You can still use Haar Cascades method")

    print("\n🚀 Ready to run face detection!")
    print("Run: python video_face_detector.py")
