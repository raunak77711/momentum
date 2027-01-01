package momentum.components;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

/**
 * Base class for components that paint themselves with Java2D (charts, badges, meters).
 * A plain JComponent subclass has no accessibility information, so screen readers could
 * not announce it; this class supplies an accessible context with a suitable role, and
 * the subclasses fill in its name and description.
 */
public abstract class PaintedComponent extends JComponent {

    private static final long serialVersionUID = 1L;

    private final AccessibleRole role;

    protected PaintedComponent(AccessibleRole role) {
        this.role = role;
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;

                @Override
                public AccessibleRole getAccessibleRole() {
                    return role;
                }
            };
        }
        return accessibleContext;
    }
}
