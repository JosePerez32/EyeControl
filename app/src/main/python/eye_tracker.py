class EyeTracker:
    def __init__(self):
        self.counter = 0
    
    def process_frame(self, frame_bytes, width, height):
        """Demo: simula detección"""
        self.counter += 1
        
        # Simula gestos cada 30 frames
        if self.counter % 30 == 0:
            gesture = "DOUBLE_BLINK"
            gaze = "LEFT"
        elif self.counter % 60 == 0:
            gesture = "LONG_BLINK"
            gaze = "RIGHT"
        else:
            gesture = None
            gaze = "CENTER"
        
        return gesture, gaze