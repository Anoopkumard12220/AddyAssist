export function BrandMark({ size = 36 }: { size?: number }) {
  return (
    <img
      src="/images/addy_logo_pro.jpg"
      width={size}
      height={size}
      alt="AddyAssist"
      style={{ width: size, height: size, borderRadius: Math.round(size * 0.28) }}
      className="shrink-0 object-cover border border-white/30 shadow-md"
    />
  );
}
