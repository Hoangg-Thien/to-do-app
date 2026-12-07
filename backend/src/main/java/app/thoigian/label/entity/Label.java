package app.thoigian.label.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
public class Label {
	@Id @GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String name;
	private String color;
	@JsonIgnore
	private int sortOrder;

	protected Label() {}

	public Label(String name, String color, int sortOrder) {
		this.name = name;
		this.color = color;
		this.sortOrder = sortOrder;
	}

	public Long getId() { return id; }
	public String getName() { return name; }
	public String getColor() { return color; }
	public void setName(String name) { this.name = name; }
	public void setColor(String color) { this.color = color; }
}
