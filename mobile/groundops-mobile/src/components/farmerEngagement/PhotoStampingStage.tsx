import { forwardRef, useEffect, useImperativeHandle, useRef, useState, type ComponentRef } from 'react';
import { Image, PixelRatio, Platform, StyleSheet, View } from 'react-native';
import { captureRef } from 'react-native-view-shot';
import {
  stampOutputDimensions,
} from '../../services/capture/photoCaptureService';
import type { PhotoCaptureMetadata } from '../../types/workspace.types';
import PhotoWatermark from './PhotoWatermark';

export interface StampingJobInput {
  uri: string;
  width?: number;
  height?: number;
  metadata: PhotoCaptureMetadata;
}

export interface StampedPhotoResult {
  uri: string;
  width: number;
  height: number;
}

export interface PhotoStamperHandle {
  stamp(job: StampingJobInput): Promise<StampedPhotoResult>;
  isBusy(): boolean;
}

interface ActiveStampingJob {
  id: number;
  uri: string;
  metadata: PhotoCaptureMetadata;
  outputWidth: number;
  outputHeight: number;
}

interface PendingStamp {
  resolve: (result: StampedPhotoResult) => void;
  reject: (error: Error) => void;
}

function nextFrame(): Promise<void> {
  return new Promise((resolve) => {
    requestAnimationFrame(() => {
      requestAnimationFrame(() => resolve());
    });
  });
}

function wait(ms: number): Promise<void> {
  return new Promise((resolve) => {
    setTimeout(resolve, ms);
  });
}

/**
 * Android Image views can still be fading/drawing for a short time after
 * onLoad. Capturing during that window yields semi-transparent pixels which
 * darken the photo (JPG fills alpha with black). Wait for the native view to
 * settle completely before taking the snapshot.
 */
async function settleBeforeCapture(): Promise<void> {
  await nextFrame();
  await wait(350);
  await nextFrame();
}

const PhotoStampingStage = forwardRef<PhotoStamperHandle>(function PhotoStampingStage(_, ref) {
  const [job, setJob] = useState<ActiveStampingJob | null>(null);
  const [layoutJobId, setLayoutJobId] = useState<number | null>(null);
  const [imageJobId, setImageJobId] = useState<number | null>(null);
  const viewRef = useRef<ComponentRef<typeof View>>(null);
  const jobRef = useRef<ActiveStampingJob | null>(null);
  const pendingRef = useRef<PendingStamp | null>(null);
  const jobIdRef = useRef(0);
  const capturedJobRef = useRef<number | null>(null);

  useImperativeHandle(ref, () => ({
    isBusy: () => jobRef.current !== null,
    stamp: (input: StampingJobInput) => {
      if (jobRef.current) {
        return Promise.reject(new Error('A photo is already being stamped.'));
      }
      return new Promise<StampedPhotoResult>((resolve, reject) => {
        const id = jobIdRef.current + 1;
        jobIdRef.current = id;
        const output = stampOutputDimensions(input.width, input.height);
        const active: ActiveStampingJob = {
          id,
          uri: input.uri,
          metadata: input.metadata,
          outputWidth: output.width,
          outputHeight: output.height,
        };
        pendingRef.current = { resolve, reject };
        jobRef.current = active;
        capturedJobRef.current = null;
        setLayoutJobId(null);
        setImageJobId(null);
        setJob(active);
      });
    },
  }), []);

  useEffect(() => {
    if (!job || !pendingRef.current) {
      return;
    }
    if (layoutJobId !== job.id || imageJobId !== job.id || capturedJobRef.current === job.id) {
      return;
    }
    capturedJobRef.current = job.id;
    let cancelled = false;
    const run = async () => {
      try {
        await settleBeforeCapture();
        if (cancelled && !pendingRef.current) {
          return;
        }
        const uri = await captureRef(viewRef, {
          format: 'png',
          quality: 1,
          result: Platform.OS === 'web' ? 'data-uri' : 'tmpfile',
          fileName: `groundops-stamp-${job.id}-${Date.now()}`,
        });
        if (!uri) {
          throw new Error('The stamped photo could not be rendered.');
        }
        pendingRef.current?.resolve({
          uri,
          width: job.outputWidth,
          height: job.outputHeight,
        });
      } catch (error) {
        pendingRef.current?.reject(
          error instanceof Error ? error : new Error('The stamped photo could not be rendered.'),
        );
      } finally {
        pendingRef.current = null;
        jobRef.current = null;
        if (!cancelled) {
          setJob(null);
          setLayoutJobId(null);
          setImageJobId(null);
        }
      }
    };
    void run();
    return () => {
      cancelled = true;
    };
  }, [job, layoutJobId, imageJobId]);

  if (!job) {
    return null;
  }

  const pixelRatio = Math.max(PixelRatio.get(), 1);
  const stageWidth = job.outputWidth / pixelRatio;
  const stageHeight = job.outputHeight / pixelRatio;

  return (
    <View
      ref={viewRef}
      collapsable={false}
      pointerEvents="none"
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      testID="farmer-engagement-stamping-stage"
      onLayout={() => setLayoutJobId(job.id)}
      style={[
        styles.stage,
        { width: stageWidth, height: stageHeight },
      ]}
    >
      <Image
        key={`stage-image-${job.id}`}
        source={{ uri: job.uri }}
        resizeMode="stretch"
        fadeDuration={0}
        onLoad={() => setImageJobId(job.id)}
        onError={() => {
          pendingRef.current?.reject(new Error('The captured photo could not be loaded for stamping.'));
          pendingRef.current = null;
          jobRef.current = null;
          setJob(null);
          setLayoutJobId(null);
          setImageJobId(null);
        }}
        style={styles.stageImage}
      />
      <PhotoWatermark
        metadata={job.metadata}
        canvasWidth={stageWidth}
        canvasHeight={stageHeight}
      />
    </View>
  );
});

export default PhotoStampingStage;

const styles = StyleSheet.create({
  stage: {
    position: 'absolute',
    left: -10000,
    top: 0,
    backgroundColor: '#FFFFFF',
    overflow: 'hidden',
  },
  stageImage: {
    position: 'absolute',
    top: 0,
    right: 0,
    bottom: 0,
    left: 0,
    width: '100%',
    height: '100%',
  },
});
