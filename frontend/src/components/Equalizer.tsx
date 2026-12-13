interface EqualizerProps {
    bars?: number;
    className?: string;
}

export function Equalizer({ bars = 24, className = "" }: EqualizerProps) {
    return (
        <div className={`equalizer ${className}`.trim()} aria-hidden="true">
            {Array.from({ length: bars }, (_, i) => (
                <span
                    key={i}
                    style={{
                        animationDelay: `${(i % 7) * 0.13}s`,
                        animationDuration: `${0.9 + (i % 5) * 0.17}s`,
                    }}
                />
            ))}
        </div>
    );
}