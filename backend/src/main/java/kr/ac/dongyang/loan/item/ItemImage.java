package kr.ac.dongyang.loan.item;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.UpdateTimestamp;

/** 품목 사진. 품목당 하나이며 기본키가 품목 ID입니다. */
@Entity
@Table(name = "item_image")
public class ItemImage {

  @Id
  @Column(name = "item_id")
  private Long itemId;

  @MapsId
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "item_id")
  private Item item;

  @Column(name = "content_type", nullable = false, length = 50)
  private String contentType;

  @Lob
  @Basic(fetch = FetchType.LAZY)
  @Column(nullable = false, columnDefinition = "longblob")
  private byte[] data;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  protected ItemImage() {}

  public ItemImage(Item item, String contentType, byte[] data) {
    this.item = item;
    this.contentType = contentType;
    this.data = data;
  }

  /** 사진을 바꿉니다. 품목당 사진은 하나입니다. */
  public void replace(String contentType, byte[] data) {
    this.contentType = contentType;
    this.data = data;
  }

  public Long getItemId() {
    return itemId;
  }

  public Item getItem() {
    return item;
  }

  public String getContentType() {
    return contentType;
  }

  public byte[] getData() {
    return data;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }
}
