USE [UEHvivu];
SET NOCOUNT ON;
SET XACT_ABORT ON;

-- Add ten linked sample records per business table, preserving existing data.
-- Historical simulated bookings do not consume availability of existing services.
-- Sample customer accounts cannot log in; existing admin credentials are unchanged.
BEGIN TRY
    BEGIN TRANSACTION;
    DECLARE @lock INT;
    EXEC @lock = sys.sp_getapplock @Resource=N'UEHvivu.sample.v1',
        @LockMode=N'Exclusive', @LockOwner=N'Transaction', @LockTimeout=10000;
    IF @lock < 0 THROW 51000, N'Không lấy được khóa nạp mẫu. Hãy thử lại.', 1;
    IF COL_LENGTH(N'dbo.booking_items', N'end_date') IS NULL
        THROW 51001, N'Chưa có đủ bảng. Khởi động ứng dụng để Flyway chạy tới V3 trước.', 1;

    DECLARE @i INT=1, @tag NVARCHAR(2), @email NVARCHAR(160), @name NVARCHAR(100),
        @dest NVARCHAR(30), @place NVARCHAR(30), @kind NVARCHAR(20),
        @title NVARCHAR(140), @resourceName NVARCHAR(140), @ref NVARCHAR(40),
        @price DECIMAL(19,2), @total DECIMAL(19,2), @nights INT, @qty INT,
        @account BIGINT, @offer BIGINT, @resource BIGINT, @stock BIGINT, @booking BIGINT,
        @date DATE, @created DATETIME2, @snapshot NVARCHAR(600);

    WHILE @i <= 10
    BEGIN
        SET @tag=RIGHT(N'00'+CAST(@i AS NVARCHAR(2)),2);
        SET @ref=N'UV-SAMPLE-V1-'+@tag;
        IF EXISTS(SELECT 1 FROM dbo.bookings WHERE request_key=N'sample-v1-'+@tag)
        BEGIN
            SET @i+=1;
            CONTINUE;
        END;
        SET @email=N'sample'+@tag+N'@example.invalid';
        SET @name=CHOOSE(@i,N'Nguyễn Minh An',N'Trần Ngọc Bình',N'Lê Hoàng Chi',
            N'Phạm Gia Duy',N'Võ Khánh Hà',N'Đặng Bảo Hân',N'Bùi Minh Khang',
            N'Đỗ Thanh Lam',N'Huỳnh Anh Minh',N'Phan Bảo Ngọc');
        SET @dest=CASE @i%3 WHEN 1 THEN N'dalat' WHEN 2 THEN N'phuquoc' ELSE N'vungtau' END;
        SET @place=CASE @dest WHEN N'dalat' THEN N'Đà Lạt' WHEN N'phuquoc' THEN N'Phú Quốc' ELSE N'Vũng Tàu' END;
        SET @kind=CASE WHEN @i<=4 THEN N'TOUR' WHEN @i<=7 THEN N'BUS' ELSE N'ROOM' END;
        SET @nights=CASE WHEN @kind=N'ROOM' THEN 1 ELSE 0 END;
        SET @qty=CASE WHEN @kind=N'ROOM' THEN 1 ELSE 2 END;
        SET @price=CASE @kind WHEN N'TOUR' THEN 350000+@i*25000 WHEN N'BUS' THEN 150000+@i*10000 ELSE 500000+@i*25000 END;
        SET @total=@price*@qty;
        SET @title=N'[Mẫu '+@tag+N'] '+CASE @kind WHEN N'TOUR' THEN N'Trải nghiệm ' WHEN N'BUS' THEN N'Xe đưa đón tại ' ELSE N'Phòng đôi tại ' END+@place;
        SET @resourceName=N'[SEED-V1-'+@tag+N'] '+@title;
        SET @date=DATEADD(DAY,-60-@i,CONVERT(DATE,DATEADD(HOUR,7,SYSUTCDATETIME())));
        SET @created=DATEADD(DAY,-7,CAST(@date AS DATETIME2));
        SET @snapshot=N'Dữ liệu mẫu: '+CAST(@qty AS NVARCHAR(10))+N' đơn vị × '+CAST(@price AS NVARCHAR(30))+N' VND. Thanh toán mô phỏng, không thu tiền thật.';

        SET @account=NULL;
        SELECT @account=id FROM dbo.accounts WHERE email=@email;
        IF @account IS NULL
        BEGIN
            INSERT dbo.accounts(email,password,full_name,role)
            VALUES(@email,N'!DISABLED_SAMPLE_ACCOUNT_NO_LOGIN',@name,N'CUSTOMER');
            SET @account=SCOPE_IDENTITY();
        END;

        INSERT dbo.resources(name,kind,destination,capacity_per_unit,nightly_price)
        VALUES(@resourceName,@kind,@dest,CASE WHEN @kind=N'ROOM' THEN 2 ELSE 1 END,
            CASE WHEN @kind=N'ROOM' THEN @price ELSE 0 END);
        SET @resource=SCOPE_IDENTITY();

        INSERT dbo.offers(title,kind,destination,description,subtitle,image_key,price,nights,discount_percent,active)
        VALUES(@title,@kind,@dest,N'Dữ liệu minh họa phục vụ báo cáo và kiểm tra quan hệ dữ liệu. Không phải dịch vụ đối tác thực. Ngừng bán để không lẫn danh mục hoạt động.',
            N'Dữ liệu mẫu lịch sử · Không mở bán',@dest,@price,@nights,0,0);
        SET @offer=SCOPE_IDENTITY();

        INSERT dbo.components(offer_id,resource_id,day_offset,duration_days,basis)
        VALUES(@offer,@resource,0,1,CASE WHEN @kind=N'ROOM' THEN N'ROOM' ELSE N'GUEST' END);

        INSERT dbo.stocks(resource_id,service_date,capacity,reserved)
        VALUES(@resource,@date,20,@qty);
        SET @stock=SCOPE_IDENTITY();

        INSERT dbo.bookings(reference,request_key,account_id,offer_id,offer_title,start_date,guests,rooms,nights,
            contact_name,phone,total,status,payment_status,created_at,expires_at,policy_snapshot,price_snapshot)
        VALUES(@ref,N'sample-v1-'+@tag,@account,@offer,@title,@date,2,
            CASE WHEN @kind=N'ROOM' THEN 1 ELSE 0 END,@nights,@name,N'00000000'+@tag,
            @total,N'COMPLETED',N'SUCCEEDED',@created,DATEADD(MINUTE,15,@created),
            N'Đơn mẫu lịch sử đã hoàn tất. Không dùng để yêu cầu dịch vụ hoặc giao dịch tiền thật.',@snapshot);
        SET @booking=SCOPE_IDENTITY();

        INSERT dbo.booking_items(booking_id,offer_id,title,start_date,end_date,guests,rooms,nights,total,price_snapshot)
        VALUES(@booking,@offer,@title,@date,DATEADD(DAY,@nights,@date),2,CASE WHEN @kind=N'ROOM' THEN 1 ELSE 0 END,@nights,@total,@snapshot);

        INSERT dbo.allocations(booking_id,stock_id,quantity,released)
        VALUES(@booking,@stock,@qty,0);

        INSERT dbo.payments(event_key,booking_id,amount,status,method,created_at)
        VALUES(N'sample-payment-v1-'+@tag,@booking,@total,N'SUCCEEDED',N'SIMULATED',DATEADD(MINUTE,2,@created));

        INSERT dbo.booking_history(booking_id,actor,message,created_at) VALUES
            (@booking,N'SEED_SAMPLE',N'Tạo đơn mẫu và ghi nhận thanh toán mô phỏng.',DATEADD(MINUTE,2,@created)),
            (@booking,N'SEED_SAMPLE',N'Hoàn tất dịch vụ mẫu trong quá khứ.',DATEADD(DAY,@nights+1,CAST(@date AS DATETIME2)));
        SET @i+=1;
    END;

    -- Verify links and totals for this dataset before committing.
    IF (SELECT COUNT(*) FROM dbo.bookings WHERE request_key LIKE N'sample-v1-[0-9][0-9]')<>10
        THROW 51002, N'Số đơn mẫu không bằng 10. Giao dịch đã hủy.',1;
    IF EXISTS(SELECT 1 FROM dbo.bookings b WHERE b.request_key LIKE N'sample-v1-[0-9][0-9]'
        AND b.total<>(SELECT SUM(i.total) FROM dbo.booking_items i WHERE i.booking_id=b.id))
        THROW 51003,N'Tổng tiền đơn không khớp chi tiết.',1;
    IF EXISTS(SELECT 1 FROM dbo.stocks s JOIN dbo.resources r ON r.id=s.resource_id
        WHERE r.name LIKE N'[[]SEED-V1-%' AND s.reserved<>(SELECT COALESCE(SUM(a.quantity),0) FROM dbo.allocations a WHERE a.stock_id=s.id AND a.released=0))
        THROW 51004,N'Số đã đặt không khớp phân bổ.',1;
    COMMIT;

    SELECT N'accounts' AS table_name,COUNT(*) AS row_count FROM dbo.accounts
    UNION ALL SELECT N'offers',COUNT(*) FROM dbo.offers
    UNION ALL SELECT N'resources',COUNT(*) FROM dbo.resources
    UNION ALL SELECT N'components',COUNT(*) FROM dbo.components
    UNION ALL SELECT N'stocks',COUNT(*) FROM dbo.stocks
    UNION ALL SELECT N'bookings',COUNT(*) FROM dbo.bookings
    UNION ALL SELECT N'booking_items',COUNT(*) FROM dbo.booking_items
    UNION ALL SELECT N'allocations',COUNT(*) FROM dbo.allocations
    UNION ALL SELECT N'payments',COUNT(*) FROM dbo.payments
    UNION ALL SELECT N'booking_history',COUNT(*) FROM dbo.booking_history;
    PRINT N'Hoàn tất: 10 bộ dữ liệu mẫu liên kết. Chạy lại không thêm trùng. Không sửa flyway_schema_history.';
END TRY
BEGIN CATCH
    IF @@TRANCOUNT>0 ROLLBACK;
    THROW;
END CATCH;
