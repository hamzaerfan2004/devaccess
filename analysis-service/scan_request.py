from pydantic import BaseModel, Field, field_validator


class ScanRequest(BaseModel):
    url: str = Field(min_length=1, max_length=2048)

    @field_validator("url")
    @classmethod
    def validate_url_not_blank(cls, value):
        if not value.strip():
            raise ValueError("URL cannot be empty or contain only whitespace")

        return value
