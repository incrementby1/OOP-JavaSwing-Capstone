package morsel.view;

import morsel.model.data.MenuItem;
import morsel.service.InputValidator;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Shared modal dialog for both adding and editing a Merchant MenuItem with image preview.
 */
public final class MenuItemDialog {

    public record Result(
            String name,
            String description,
            double price,
            String category,
            File selectedImageFile,
            String existingImagePath
    ) {}

    private MenuItemDialog() {
    }

    public static Optional<Result> show(Component parent, MenuItem existing) {
        boolean isEdit = existing != null;

        String initialPrice = "";
        if (isEdit && Double.isFinite(existing.getPrice())) {
            initialPrice = BigDecimal.valueOf(existing.getPrice())
                    .setScale(2, RoundingMode.HALF_UP)
                    .toPlainString();
        }

        JTextField nameField = new JTextField(isEdit ? existing.getName() : "", 20);
        JTextField descField = new JTextField(isEdit && existing.getDescription() != null ? existing.getDescription() : "", 20);
        JTextField priceField = new JTextField(initialPrice, 20);
        JTextField categoryField = new JTextField(isEdit && existing.getCategory() != null ? existing.getCategory() : "", 20);

        String existingImagePath = isEdit ? existing.getImagePath() : null;
        JLabel previewLabel = new JLabel(ImageUtils.loadThumbnail(existingImagePath, 48, 48));
        JLabel imageLabel = new JLabel(
                existingImagePath == null || existingImagePath.isBlank() ? "No image selected" : existingImagePath
        );
        JButton chooseBtn = new JButton(isEdit ? "Replace Image" : "Choose Image");
        File[] selectedImage = new File[1];

        chooseBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Choose Food Image");
            chooser.setFileFilter(new FileNameExtensionFilter("Image Files (JPG, JPEG, PNG, GIF)", "jpg", "jpeg", "png", "gif"));
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                selectedImage[0] = chooser.getSelectedFile();
                imageLabel.setText(selectedImage[0].getName());
                previewLabel.setIcon(ImageUtils.loadThumbnail(selectedImage[0].getAbsolutePath(), 48, 48));
            }
        });

        JPanel imagePanel = new JPanel(new BorderLayout(8, 0));
        imagePanel.setOpaque(false);
        imagePanel.add(previewLabel, BorderLayout.WEST);
        imagePanel.add(imageLabel, BorderLayout.CENTER);
        imagePanel.add(chooseBtn, BorderLayout.EAST);

        JPanel form = UiBuilder.form()
                .padding(12, 12, 12, 12)
                .row("Name:", nameField)
                .row("Description:", descField)
                .row("Price:", priceField)
                .row("Category:", categoryField)
                .row(isEdit ? "Food Image:" : "Food Image (optional):", imagePanel)
                .build();

        while (true) {
            int option = JOptionPane.showConfirmDialog(
                    parent,
                    form,
                    isEdit ? "Edit Menu Item" : "Add Menu Item",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );
            if (option != JOptionPane.OK_OPTION) {
                return Optional.empty();
            }

            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                UiComponents.showError(parent, "Name cannot be empty.");
                continue;
            }

            BigDecimal parsedPrice;
            try {
                parsedPrice = InputValidator.parseAndValidatePrice(priceField.getText());
            } catch (IllegalArgumentException ex) {
                UiComponents.showError(parent, ex.getMessage());
                continue;
            }

            return Optional.of(new Result(
                    name,
                    descField.getText().trim(),
                    parsedPrice.doubleValue(),
                    categoryField.getText().trim(),
                    selectedImage[0],
                    existingImagePath
            ));
        }
    }
}
