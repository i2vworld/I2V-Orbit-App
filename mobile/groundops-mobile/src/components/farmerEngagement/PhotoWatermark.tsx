import { StyleSheet, Text, View } from 'react-native';
import { fonts } from '../../constants/theme';
import { watermarkLines } from '../../services/capture/photoCaptureService';
import type { PhotoCaptureMetadata } from '../../types/workspace.types';

interface PhotoWatermarkProps {
  metadata: PhotoCaptureMetadata;
  canvasWidth: number;
  canvasHeight: number;
}

export default function PhotoWatermark({
  metadata,
  canvasWidth,
  canvasHeight,
}: PhotoWatermarkProps) {
  const lines = watermarkLines(metadata);
  const shortestEdge = Math.min(canvasWidth, canvasHeight);
  const fontSize = Math.max(5.5, Math.min(canvasWidth * 0.029, canvasHeight * 0.042));
  const lineHeight = fontSize * 1.34;
  const margin = Math.max(4, shortestEdge * 0.03);
  const paddingHorizontal = fontSize * 0.85;
  const paddingVertical = fontSize * 0.72;

  return (
    <View
      pointerEvents="none"
      style={[
        styles.box,
        {
          left: margin,
          right: margin,
          bottom: margin,
          paddingHorizontal,
          paddingVertical,
          borderRadius: Math.max(4, fontSize * 0.45),
        },
      ]}
    >
      <Text
        allowFontScaling={false}
        style={[
          styles.text,
          styles.primary,
          { fontSize, lineHeight },
        ]}
      >
        {lines[0]}
      </Text>
      <Text
        allowFontScaling={false}
        numberOfLines={2}
        ellipsizeMode="tail"
        style={[styles.text, { fontSize, lineHeight }]}
      >
        {lines[1]}
      </Text>
      <Text allowFontScaling={false} style={[styles.text, { fontSize, lineHeight }]}>
        {lines[2]}
      </Text>
      <Text allowFontScaling={false} style={[styles.text, { fontSize, lineHeight }]}>
        {lines[3]}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    position: 'absolute',
    backgroundColor: 'rgba(8,12,18,0.66)',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.16)',
  },
  text: {
    color: '#FFFFFF',
    fontFamily: fonts.regular,
  },
  primary: {
    fontFamily: fonts.bold,
  },
});
