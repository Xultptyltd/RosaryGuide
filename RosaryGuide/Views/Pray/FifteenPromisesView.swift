import SwiftUI

struct FifteenPromisesView: View {
    @Environment(\.guideLayout) private var layout
    @Environment(\.palette) private var palette

    var body: some View {
        ScrollView(showsIndicators: false) {
            VStack(alignment: .leading, spacing: AppTheme.Space.xl) {
                VStack(alignment: .leading, spacing: AppTheme.sectionTitleGap) {
                    GuideSectionLabel(text: "The Rosary", prominence: .strong)
                    Text(RosaryPromises.heading)
                        .font(AppTheme.TypeRole.screenTitle)
                        .foregroundStyle(palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityAddTraits(.isHeader)
                }

                Text(RosaryPromises.provenance)
                    .font(AppTheme.TypeRole.callout)
                    .lineSpacing(8)
                    .foregroundStyle(palette.dim)
                    .fixedSize(horizontal: false, vertical: true)

                VStack(spacing: 0) {
                    ForEach(Array(RosaryPromises.items.enumerated()), id: \.offset) { index, text in
                        HStack(alignment: .firstTextBaseline, spacing: AppTheme.Space.md) {
                            Text("\(index + 1)")
                                .font(AppTheme.TypeRole.sectionLabel)
                                .foregroundStyle(palette.dim)
                                .frame(width: 28, alignment: .leading)
                                .accessibilityHidden(true)
                            Text(text)
                                .font(AppTheme.TypeRole.callout)
                                .lineSpacing(6)
                                .foregroundStyle(palette.ink)
                                .fixedSize(horizontal: false, vertical: true)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(.vertical, AppTheme.Space.lg)
                        .accessibilityElement(children: .combine)
                        .accessibilityLabel("\(index + 1). \(text)")
                        if index < RosaryPromises.items.count - 1 {
                            Hairline()
                        }
                    }
                }
                .padding(.horizontal, AppTheme.Space.lg)
                .guideSurface(in: RoundedRectangle(cornerRadius: AppTheme.containerRadius, style: .continuous))
            }
            .guideScreenMargins()
            .padding(.top, AppTheme.Space.xxl)
            .padding(.bottom, layout.sectionSpacing)
            .guideReadableColumn(preferred: AppTheme.Layout.articlePreferredWidth)
        }
        .guideTabBarPadding()
        .guideDetailChrome(RosaryPromises.title)
    }
}
